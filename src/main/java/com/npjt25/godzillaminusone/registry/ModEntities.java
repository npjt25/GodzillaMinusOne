package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.MeteorEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaStatueEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStatueEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LightningRodSpearEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.entity.NuclearBombEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.SearchlightEntity;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.npjt25.godzillaminusone.entity.TankShellEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GodzillaMinusOne.MODID);

    public static final RegistryObject<EntityType<GodzillaEntity>> GODZILLA = ENTITIES.register("godzilla",
            () -> EntityType.Builder.of(GodzillaEntity::new, MobCategory.MONSTER)
                    .sized(10.0F, 40.0F)
                    .fireImmune()
                    .clientTrackingRange(20)
                    .build(GodzillaMinusOne.id("godzilla").toString()));

    /** Godzilla Minus Zero: Minus One evolved, twice his height (hitbox too). */
    public static final RegistryObject<EntityType<GodzillaMinusZeroEntity>> GODZILLA_MINUS_ZERO = ENTITIES.register("godzilla_minus_zero",
            () -> EntityType.Builder.of(GodzillaMinusZeroEntity::new, MobCategory.MONSTER)
                    .sized(10.0F * (float) GodzillaMinusZeroEntity.SCALE, 40.0F * (float) GodzillaMinusZeroEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .build(GodzillaMinusOne.id("godzilla_minus_zero").toString()));

    public static final RegistryObject<EntityType<ShindenEntity>> SHINDEN = ENTITIES.register("shinden",
            () -> EntityType.Builder.of(ShindenEntity::new, MobCategory.MISC)
                    .sized(5.0F, 3.0F)
                    .clientTrackingRange(16)
                    .build(GodzillaMinusOne.id("shinden").toString()));

    public static final RegistryObject<EntityType<NavalMineEntity>> NAVAL_MINE = ENTITIES.register("naval_mine",
            () -> EntityType.Builder.of(NavalMineEntity::new, MobCategory.MISC)
                    .sized(3.0F, 3.0F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(GodzillaMinusOne.id("naval_mine").toString()));

    /** King Ghidorah: as tall as Godzilla Minus Zero, with his hitbox. */
    public static final RegistryObject<EntityType<KingGhidorahEntity>> KING_GHIDORAH = ENTITIES.register("king_ghidorah",
            () -> EntityType.Builder.of(KingGhidorahEntity::new, MobCategory.MONSTER)
                    .sized(10.0F * (float) GodzillaMinusZeroEntity.SCALE, 40.0F * (float) GodzillaMinusZeroEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .build(GodzillaMinusOne.id("king_ghidorah").toString()));

    /** G-Ghidorah (0.2.0): King Ghidorah mutated by Minus Zero's atomic energy; his size and hitbox. */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.GGhidorahEntity>> G_GHIDORAH = ENTITIES.register("g_ghidorah",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.GGhidorahEntity>of(com.npjt25.godzillaminusone.entity.GGhidorahEntity::new, MobCategory.MONSTER)
                    .sized(10.0F * (float) GodzillaMinusZeroEntity.SCALE, 40.0F * (float) GodzillaMinusZeroEntity.SCALE)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .build(GodzillaMinusOne.id("g_ghidorah").toString()));

    /** Where King Ghidorah's blue anti-gravity beams strike: everything near it floats. Never saved. */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity>> ANTI_GRAVITY_FIELD = ENTITIES.register("anti_gravity_field",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity>of(com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity::new, MobCategory.MISC)
                    .sized(4.0F, 4.0F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(24)
                    .updateInterval(100)
                    .build(GodzillaMinusOne.id("anti_gravity_field").toString()));

    /** A piece of a street floating in it (each side works out where it is: nothing sent as it floats). */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.LiftedBlocksEntity>> LIFTED_BLOCKS = ENTITIES.register("lifted_blocks",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.LiftedBlocksEntity>of(com.npjt25.godzillaminusone.entity.LiftedBlocksEntity::new, MobCategory.MISC)
                    .sized(4.0F, 4.0F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(200)
                    .setShouldReceiveVelocityUpdates(false)
                    .build(GodzillaMinusOne.id("lifted_blocks").toString()));

    public static final RegistryObject<EntityType<OdoIslandMonsterEntity>> ODO_ISLAND_MONSTER = ENTITIES.register("odo_island_monster",
            () -> EntityType.Builder.of(OdoIslandMonsterEntity::new, MobCategory.MONSTER)
                    .sized(9.0F, 14.0F)
                    .clientTrackingRange(16)
                    .build(GodzillaMinusOne.id("odo_island_monster").toString()));

    public static final RegistryObject<EntityType<SearchlightEntity>> SEARCHLIGHT = ENTITIES.register("searchlight",
            () -> EntityType.Builder.<SearchlightEntity>of(SearchlightEntity::new, MobCategory.MISC)
                    .sized(2.0F, 2.4F)
                    .clientTrackingRange(10)
                    .build(GodzillaMinusOne.id("searchlight").toString()));

    public static final RegistryObject<EntityType<NuclearBombEntity>> NUCLEAR_BOMB = ENTITIES.register("nuclear_bomb",
            () -> EntityType.Builder.<NuclearBombEntity>of(NuclearBombEntity::new, MobCategory.MISC)
                    .sized(1.0F, 3.0F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build(GodzillaMinusOne.id("nuclear_bomb").toString()));

    /** A fish dead of Godzilla's radiation, floating (entity.SeaAround). */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.FishCorpseEntity>> FISH_CORPSE = ENTITIES.register("fish_corpse",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.FishCorpseEntity>of(com.npjt25.godzillaminusone.entity.FishCorpseEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.3F)
                    .fireImmune()
                    .clientTrackingRange(6)
                    .updateInterval(4)
                    .setShouldReceiveVelocityUpdates(false)
                    .build(GodzillaMinusOne.id("fish_corpse").toString()));

    public static final RegistryObject<EntityType<ShinseiMaruEntity>> SHINSEI_MARU = ENTITIES.register("shinsei_maru",
            () -> EntityType.Builder.<ShinseiMaruEntity>of(ShinseiMaruEntity::new, MobCategory.MISC)
                    .sized(16.5F, 6.6F)   // (all of her, whichever way she heads, up to her masthead: see ShinseiMaruEntity's parts)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build(GodzillaMinusOne.id("shinsei_maru").toString()));

    /**
     * The Kawanishi H8K2 "Emily" (her box: her hull whichever way she heads; what's clicked and hit are her parts). The
     * server flies her and every client works out her speed for itself, so the game needn't send that as well.
     */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.EmilyEntity>> EMILY = ENTITIES.register("emily",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.EmilyEntity>of(com.npjt25.godzillaminusone.entity.EmilyEntity::new, MobCategory.MISC)
                    .sized(28.0F, 8.6F)
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .setShouldReceiveVelocityUpdates(false)
                    .build(GodzillaMinusOne.id("emily").toString()));

    /**
     * The IJN Takao (her box only a stub amidships: what's stood on, clicked and hit is her own shape, entity.TakaoShape). The
     * server has the helm; every client works out how she moves in between for itself.
     */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.TakaoEntity>> TAKAO = ENTITIES.register("takao",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.TakaoEntity>of(com.npjt25.godzillaminusone.entity.TakaoEntity::new, MobCategory.MISC)
                    .sized(20.0F, 24.0F)
                    .fireImmune()
                    .clientTrackingRange(20)
                    .updateInterval(1)
                    .setShouldReceiveVelocityUpdates(false)
                    .build(GodzillaMinusOne.id("takao").toString()));

    /** One of her main battery's shells (it says itself how it left the barrel: too fast for the game's own packet). */
    public static final RegistryObject<EntityType<com.npjt25.godzillaminusone.entity.TakaoShellEntity>> TAKAO_SHELL = ENTITIES.register("takao_shell",
            () -> EntityType.Builder.<com.npjt25.godzillaminusone.entity.TakaoShellEntity>of(com.npjt25.godzillaminusone.entity.TakaoShellEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .fireImmune()
                    .clientTrackingRange(20)
                    .updateInterval(10)
                    .setShouldReceiveVelocityUpdates(false)
                    .build(GodzillaMinusOne.id("takao_shell").toString()));

    // Posed Godzilla statues for thumbnails: /summon only (no egg, no natural spawns).
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_CHARGING_ROAR =
            statue("godzilla_pose_charging_roar", GodzillaStatueEntity.Stance.CHARGING_ROAR);
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_TAIL_WHIP =
            statue("godzilla_pose_tail_whip", GodzillaStatueEntity.Stance.TAIL_WHIP);
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_SKY_ROAR =
            statue("godzilla_pose_sky_roar", GodzillaStatueEntity.Stance.SKY_ROAR);
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_POSTER_SNARL =
            statue("godzilla_pose_poster_snarl", GodzillaStatueEntity.Stance.POSTER_SNARL);
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_TAIL_HOOK =
            statue("godzilla_pose_tail_hook", GodzillaStatueEntity.Stance.TAIL_HOOK);
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> GODZILLA_POSE_HUNCHED_SNARL =
            statue("godzilla_pose_hunched_snarl", GodzillaStatueEntity.Stance.HUNCHED_SNARL);
    /** Godzilla Minus Zero and King Ghidorah wrestling: Minus Zero's statue, which sets King Ghidorah's behind it. */
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> MINUS_ZERO_POSE_GRAPPLE =
            statue("minus_zero_pose_grapple", GodzillaStatueEntity.Stance.GRAPPLE, 20.0F, 80.0F);
    /** Godzilla Minus Zero on his own, in his pose from the grapple. */
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> MINUS_ZERO_POSE_GRAPPLE_ROAR =
            statue("minus_zero_pose_grapple_roar", GodzillaStatueEntity.Stance.GRAPPLE_ROAR, 20.0F, 80.0F);
    /** The grapple again, King Ghidorah's beams not firing: Minus Zero's statue, which sets King Ghidorah's behind it. */
    public static final RegistryObject<EntityType<GodzillaStatueEntity>> MINUS_ZERO_POSE_GRAPPLE2 =
            statue("minus_zero_pose_grapple2", GodzillaStatueEntity.Stance.GRAPPLE2, 20.0F, 80.0F);
    public static final RegistryObject<EntityType<KingGhidorahStatueEntity>> KING_GHIDORAH_POSE_AIR_ATTACK =
            ghidorahStatue("king_ghidorah_pose_air_attack", KingGhidorahStatueEntity.Stance.AIR_ATTACK);
    /** King Ghidorah in his pose from the grapple, his three beams firing: on his own, or Minus Zero's statue's half of it. */
    public static final RegistryObject<EntityType<KingGhidorahStatueEntity>> KING_GHIDORAH_POSE_GRAPPLE =
            ghidorahStatue("king_ghidorah_pose_grapple", KingGhidorahStatueEntity.Stance.GRAPPLE);
    /** King Ghidorah in his pose from the grapple, his beams not firing: on his own, or Minus Zero's grapple2's half. */
    public static final RegistryObject<EntityType<KingGhidorahStatueEntity>> KING_GHIDORAH_POSE_GRAPPLE2 =
            ghidorahStatue("king_ghidorah_pose_grapple2", KingGhidorahStatueEntity.Stance.GRAPPLE2);

    /** Ghidorah, the one-headed wyvern boss: its hitbox round its body (its neck, wings and tail reach well beyond). */
    public static final RegistryObject<EntityType<GhidorahEntity>> GHIDORAH = ENTITIES.register("ghidorah",
            () -> EntityType.Builder.of(GhidorahEntity::new, MobCategory.MONSTER)
                    .sized(24.0F, 46.0F)
                    .fireImmune()
                    .clientTrackingRange(32)
                    .updateInterval(1)
                    .build(GodzillaMinusOne.id("ghidorah").toString()));

    /** Ghidorah's meteor falling (only to be seen: entity.GhidorahMeteor has the meteor itself, and lands it). */
    public static final RegistryObject<EntityType<MeteorEntity>> GHIDORAH_METEOR = ENTITIES.register("ghidorah_meteor",
            () -> EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(4.0F, 4.0F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(32)
                    .updateInterval(100)
                    .build(GodzillaMinusOne.id("ghidorah_meteor").toString()));

    public static final RegistryObject<EntityType<LightningRodSpearEntity>> LIGHTNING_ROD_SPEAR = ENTITIES.register("lightning_rod_spear",
            () -> EntityType.Builder.<LightningRodSpearEntity>of(LightningRodSpearEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .fireImmune()
                    .clientTrackingRange(8)
                    .updateInterval(20)
                    .build(GodzillaMinusOne.id("lightning_rod_spear").toString()));

    /** The tank (T-90A): its hitbox round the hull (its gun reaches well beyond, forwards). */
    public static final RegistryObject<EntityType<TankEntity>> TANK = ENTITIES.register("tank",
            () -> EntityType.Builder.of(TankEntity::new, MobCategory.MISC)
                    .sized(3.8F, 2.8F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .build(GodzillaMinusOne.id("tank").toString()));

    public static final RegistryObject<EntityType<TankShellEntity>> TANK_SHELL = ENTITIES.register("tank_shell",
            () -> EntityType.Builder.<TankShellEntity>of(TankShellEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(5)
                    .build(GodzillaMinusOne.id("tank_shell").toString()));

    private static RegistryObject<EntityType<GodzillaStatueEntity>> statue(String name, GodzillaStatueEntity.Stance stance) {
        return statue(name, stance, 10.0F, 40.0F);
    }

    private static RegistryObject<EntityType<GodzillaStatueEntity>> statue(String name, GodzillaStatueEntity.Stance stance, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.<GodzillaStatueEntity>of((type, level) -> new GodzillaStatueEntity(type, level, stance), MobCategory.MISC)
                .sized(width, height)
                .fireImmune()
                .clientTrackingRange(20)
                .updateInterval(20)
                .build(GodzillaMinusOne.id(name).toString()));
    }

    private static RegistryObject<EntityType<KingGhidorahStatueEntity>> ghidorahStatue(String name, KingGhidorahStatueEntity.Stance stance) {
        return ENTITIES.register(name, () -> EntityType.Builder.<KingGhidorahStatueEntity>of((type, level) -> new KingGhidorahStatueEntity(type, level, stance), MobCategory.MISC)
                .sized(20.0F, 80.0F)
                .fireImmune()
                .clientTrackingRange(20)
                .updateInterval(20)
                .build(GodzillaMinusOne.id(name).toString()));
    }

    private ModEntities() {
    }
}
