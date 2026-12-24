package com.npjt25.godzillaminusone.mixin;

import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How big an explosion is (entity.TakaoDecks: what it does to her hull). */
@Mixin(Explosion.class)
public interface ExplosionAccessor {
    @Accessor("radius")
    float godzillaminusone$radius();
}
