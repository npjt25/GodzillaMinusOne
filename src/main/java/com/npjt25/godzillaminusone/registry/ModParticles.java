package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * One particle type per add-on particle texture. The effects themselves (sizes, colours, motion) are
 * built client-side in {@code client.particle.Fx}, mirroring the add-on's Bedrock particle files.
 */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, GodzillaMinusOne.MODID);

    public static final RegistryObject<SimpleParticleType> GLOW = register("glow");
    public static final RegistryObject<SimpleParticleType> BLUE_FLAME = register("blue_flame");
    public static final RegistryObject<SimpleParticleType> SMOKE = register("smoke");
    public static final RegistryObject<SimpleParticleType> SHOCKWAVE = register("shockwave");
    public static final RegistryObject<SimpleParticleType> BLACK_RAIN = register("black_rain");
    public static final RegistryObject<SimpleParticleType> GUNLIGHT = register("gunlight");
    public static final RegistryObject<SimpleParticleType> MUSHROOM = register("mushroom");
    /** The sea Godzilla Minus Zero throws up after an Emily (client.EmilyChaseEffects): flung spray, mist, great thick banks of it, falling drops. */
    public static final RegistryObject<SimpleParticleType> WATER_SPRAY = register("water_spray");
    public static final RegistryObject<SimpleParticleType> WATER_MIST = register("water_mist");
    public static final RegistryObject<SimpleParticleType> WATER_BANK = register("water_bank");
    public static final RegistryObject<SimpleParticleType> WATER_DROP = register("water_drop");

    /** Godzilla Minus One and the Takao (client.TakaoEncounterEffects): smoke in great billows. */
    public static final RegistryObject<SimpleParticleType> HEAVY_SMOKE = register("heavy_smoke");
    /** Light with no colour of its own (GLOW's is orange), and the same come up through water, broken by the waves. */
    public static final RegistryObject<SimpleParticleType> LIGHT = register("light");
    public static final RegistryObject<SimpleParticleType> SEA_LIGHT = register("sea_light");
    /** The water of Godzilla Minus One's breath out of the sea, soft however close it's seen: flung up; foam on the sea; fine mist. */
    public static final RegistryObject<SimpleParticleType> SEA_SPRAY = register("sea_spray");
    public static final RegistryObject<SimpleParticleType> SEA_FOAM = register("sea_foam");
    public static final RegistryObject<SimpleParticleType> SEA_MIST = register("sea_mist");
    /** LIGHT for adding only, fading to black, not to see-through (the game leaves out whatever's under a tenth there: a rim, on a big one). */
    public static final RegistryObject<SimpleParticleType> BLAZE = register("blaze");
    /** What flies off her: torn plates, girders, pipes, railing, planks. */
    public static final RegistryObject<SimpleParticleType> WRECKAGE = register("wreckage");

    private static RegistryObject<SimpleParticleType> register(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(true));
    }

    private ModParticles() {
    }
}
