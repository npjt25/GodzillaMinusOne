package com.npjt25.godzillaminusone.mixin.shaders;

import com.npjt25.godzillaminusone.client.ShaderStorm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oculus (or Iris), if it's there: as it tells each of a shader pack's programs the time of day, King Ghidorah's storm is told it too
 * (client.ShaderStorm). In a list of its own that nothing depends on: without Oculus, or with one that's changed, there's only no storm in the pack.
 */
@Pseudo
@Mixin(targets = {"net.irisshaders.iris.uniforms.WorldTimeUniforms", "net.coderbot.iris.uniforms.WorldTimeUniforms"}, remap = false)
public abstract class WorldTimeUniformsMixin {
    @Inject(method = "addWorldTimeUniforms", at = @At("TAIL"), remap = false, require = 0)
    private static void godzillaminusone$theStorm(@Coerce Object uniforms, CallbackInfo ci) {
        ShaderStorm.tell(uniforms);
    }
}
