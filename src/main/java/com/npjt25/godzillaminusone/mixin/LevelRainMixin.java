package com.npjt25.godzillaminusone.mixin;

import com.npjt25.godzillaminusone.client.StormClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With enableStormRain on, rain falls for whoever's under King Ghidorah's storm, and for nobody else (client.StormClient). And with a
 * shader pack on, the pack's told it's overcast there, though no rain's drawn (LevelRendererMixin).
 */
@Mixin(Level.class)
public abstract class LevelRainMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$rainUnderTheStorm(float partialTick, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel) {
            float rain = Math.max(StormClient.rain(partialTick), StormClient.overcast(partialTick));
            if (rain > cir.getReturnValue()) {
                cir.setReturnValue(rain);
            }
        }
    }
}
