package com.npjt25.godzillaminusone.mixin;

import com.npjt25.godzillaminusone.entity.TakaoDecks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/** The Takao's decks and walls are there for whoever looks round them for what they'd walk into, or point at (entity.TakaoDecks). */
@Mixin(Level.class)
public abstract class LevelEntitiesMixin {
    @Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$decks(@Nullable Entity asking, AABB box, Predicate<? super Entity> wanted, CallbackInfoReturnable<List<Entity>> cir) {
        List<Entity> found = cir.getReturnValue();
        List<Entity> all = TakaoDecks.with((Level) (Object) this, asking, box, wanted, found);
        if (all != found) {
            cir.setReturnValue(all);
        }
    }
}
