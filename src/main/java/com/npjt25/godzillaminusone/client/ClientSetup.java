package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.client.render.GodzillaMinusZeroRenderer;
import com.npjt25.godzillaminusone.client.render.GodzillaRenderer;
import com.npjt25.godzillaminusone.client.render.GodzillaStatueRenderer;
import com.npjt25.godzillaminusone.client.render.KingGhidorahStatueRenderer;
import com.npjt25.godzillaminusone.client.render.KingGhidorahRenderer;
import com.npjt25.godzillaminusone.client.render.NavalMineRenderer;
import com.npjt25.godzillaminusone.client.render.NuclearBombRenderer;
import com.npjt25.godzillaminusone.client.render.OdoIslandMonsterRenderer;
import com.npjt25.godzillaminusone.client.render.SearchlightRenderer;
import com.npjt25.godzillaminusone.client.render.ShindenRenderer;
import com.npjt25.godzillaminusone.client.render.ShinseiMaruRenderer;
import com.npjt25.godzillaminusone.entity.EffectHooks;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModMenus;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        EffectHooks.particleKeyframe = Fx::keyframe;
        EffectHooks.beamImpact = Fx::beamImpact;
        EffectHooks.ghidorah = GhidorahEffects::tick;
        EffectHooks.antiGravity = GhidorahEffects::antiGravity;
        EffectHooks.ghidorahLightning = GhidorahEffects::lightning;
        EffectHooks.transformation = TransformationEffects::tick;
        event.enqueueWork(() -> MenuScreens.register(ModMenus.SHINSEI_MARU.get(), ShinseiMaruScreen::new));
        // the monster radar's light (its model's overrides: its light / 5: 0 green, 0.2 yellow, 0.4 red, 0.6 orange,
        // 0.8 purple, 1 white)
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                com.npjt25.godzillaminusone.registry.ModItems.MONSTER_RADAR.get(), GodzillaMinusOne.id("radar"),
                (stack, level, holder, seed) -> com.npjt25.godzillaminusone.item.MonsterRadarItem.light(stack) / 5.0F));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GODZILLA.get(), GodzillaRenderer::new);
        event.registerEntityRenderer(ModEntities.GHIDORAH_METEOR.get(), com.npjt25.godzillaminusone.client.render.MeteorRenderer::new);
        event.registerEntityRenderer(ModEntities.ANTI_GRAVITY_FIELD.get(), com.npjt25.godzillaminusone.client.render.AntiGravityFieldRenderer::new);
        event.registerEntityRenderer(ModEntities.LIFTED_BLOCKS.get(), com.npjt25.godzillaminusone.client.render.LiftedBlocksRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_MINUS_ZERO.get(), GodzillaMinusZeroRenderer::new);
        event.registerEntityRenderer(ModEntities.SHINDEN.get(), ShindenRenderer::new);
        event.registerEntityRenderer(ModEntities.NAVAL_MINE.get(), NavalMineRenderer::new);
        event.registerEntityRenderer(ModEntities.ODO_ISLAND_MONSTER.get(), OdoIslandMonsterRenderer::new);
        event.registerEntityRenderer(ModEntities.KING_GHIDORAH.get(), KingGhidorahRenderer::new);
        event.registerEntityRenderer(ModEntities.G_GHIDORAH.get(), com.npjt25.godzillaminusone.client.render.GGhidorahRenderer::new);
        event.registerEntityRenderer(ModEntities.GHIDORAH.get(), com.npjt25.godzillaminusone.client.render.GhidorahRenderer::new);
        event.registerEntityRenderer(ModEntities.LIGHTNING_ROD_SPEAR.get(), com.npjt25.godzillaminusone.client.render.LightningRodSpearRenderer::new);
        event.registerEntityRenderer(ModEntities.SEARCHLIGHT.get(), SearchlightRenderer::new);
        event.registerEntityRenderer(ModEntities.NUCLEAR_BOMB.get(), NuclearBombRenderer::new);
        event.registerEntityRenderer(ModEntities.FISH_CORPSE.get(), com.npjt25.godzillaminusone.client.render.FishCorpseRenderer::new);
        event.registerEntityRenderer(ModEntities.SHINSEI_MARU.get(), ShinseiMaruRenderer::new);
        event.registerEntityRenderer(ModEntities.EMILY.get(), com.npjt25.godzillaminusone.client.render.EmilyRenderer::new);
        event.registerEntityRenderer(ModEntities.TAKAO.get(), com.npjt25.godzillaminusone.client.render.TakaoRenderer::new);
        event.registerEntityRenderer(ModEntities.TAKAO_SHELL.get(), com.npjt25.godzillaminusone.client.render.TakaoShellRenderer::new);
        event.registerEntityRenderer(ModEntities.TANK.get(), com.npjt25.godzillaminusone.client.render.TankRenderer::new);
        event.registerEntityRenderer(ModEntities.TANK_SHELL.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_CHARGING_ROAR.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_TAIL_WHIP.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_SKY_ROAR.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_POSTER_SNARL.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_TAIL_HOOK.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.GODZILLA_POSE_HUNCHED_SNARL.get(), GodzillaStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.MINUS_ZERO_POSE_GRAPPLE.get(), GodzillaStatueRenderer::minusZero);
        event.registerEntityRenderer(ModEntities.MINUS_ZERO_POSE_GRAPPLE_ROAR.get(), GodzillaStatueRenderer::minusZero);
        event.registerEntityRenderer(ModEntities.MINUS_ZERO_POSE_GRAPPLE2.get(), GodzillaStatueRenderer::minusZero);
        event.registerEntityRenderer(ModEntities.KING_GHIDORAH_POSE_AIR_ATTACK.get(), KingGhidorahStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.KING_GHIDORAH_POSE_GRAPPLE.get(), KingGhidorahStatueRenderer::new);
        event.registerEntityRenderer(ModEntities.KING_GHIDORAH_POSE_GRAPPLE2.get(), KingGhidorahStatueRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        for (RegistryObject<SimpleParticleType> type : List.of(ModParticles.GLOW, ModParticles.BLUE_FLAME, ModParticles.SMOKE,
                ModParticles.SHOCKWAVE, ModParticles.BLACK_RAIN, ModParticles.GUNLIGHT, ModParticles.MUSHROOM,
                ModParticles.WATER_SPRAY, ModParticles.WATER_MIST, ModParticles.WATER_BANK, ModParticles.WATER_DROP, ModParticles.HEAVY_SMOKE,
                ModParticles.LIGHT, ModParticles.BLAZE, ModParticles.SEA_LIGHT, ModParticles.SEA_SPRAY, ModParticles.SEA_FOAM, ModParticles.SEA_MIST,
                ModParticles.WRECKAGE)) {
            SimpleParticleType particleType = type.get();
            // The big effects are built directly by client.particle.Fx; the provider captures the sprites and
            // gives /particle a plain version of each.
            event.registerSpriteSet(particleType, sprites -> {
                Fx.registerSprites(particleType, sprites);
                return (options, level, x, y, z, dx, dy, dz) -> Fx.basic(particleType, level, x, y, z, dx, dy, dz);
            });
        }
    }

    /** The "Config" button in the mods list opens the mod's settings screen. */
    public static void registerConfigScreen() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new ModConfigScreen(parent)));
    }

    private ClientSetup() {
    }
}
