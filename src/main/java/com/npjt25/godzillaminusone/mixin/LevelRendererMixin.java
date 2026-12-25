package com.npjt25.godzillaminusone.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.npjt25.godzillaminusone.client.StormClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under King Ghidorah's storm (client.StormClient) the game's own clouds are left out: they fade away as it gathers, and are back as
 * it goes. (It does without if another mod draws the clouds its own way.)
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true, require = 0)
    private void godzillaminusone$onlyTheStorms(PoseStack pose, Matrix4f projection, float partialTick, double x, double y, double z, CallbackInfo ci) {
        float left = StormClient.otherClouds(partialTick);
        if (left < 0.02F) {
            ci.cancel();
        } else if (left < 1.0F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, left);
        }
    }

    @Inject(method = "renderClouds", at = @At("RETURN"), require = 0)
    private void godzillaminusone$asItWas(PoseStack pose, Matrix4f projection, float partialTick, double x, double y, double z, CallbackInfo ci) {
        if (StormClient.otherClouds(partialTick) < 1.0F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
