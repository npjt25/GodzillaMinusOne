package com.npjt25.godzillaminusone.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.npjt25.godzillaminusone.client.StormClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under King Ghidorah's storm (client.StormClient): the game's own clouds are left out, and rain's drawn and heard only as much as
 * it falls, whatever a shader pack's told. (Each of these does without if another mod's changed what it goes into.)
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true, require = 0)
    private void godzillaminusone$onlyTheStorms(PoseStack pose, Matrix4f projection, float partialTick, double x, double y, double z, CallbackInfo ci) {
        if (StormClient.noOtherClouds(partialTick)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), require = 0)
    private void godzillaminusone$rainDrawn(LightTexture light, float partialTick, double x, double y, double z, CallbackInfo ci) {
        StormClient.rainDrawn = true;
    }

    @Inject(method = "renderSnowAndRain", at = @At("RETURN"), require = 0)
    private void godzillaminusone$rainWasDrawn(LightTexture light, float partialTick, double x, double y, double z, CallbackInfo ci) {
        StormClient.rainDrawn = false;
    }

    @Inject(method = "tickRain", at = @At("HEAD"), require = 0)
    private void godzillaminusone$rainHeard(Camera camera, CallbackInfo ci) {
        StormClient.rainDrawn = true;
    }

    @Inject(method = "tickRain", at = @At("RETURN"), require = 0)
    private void godzillaminusone$rainWasHeard(Camera camera, CallbackInfo ci) {
        StormClient.rainDrawn = false;
    }
}
