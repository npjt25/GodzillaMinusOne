package com.npjt25.godzillaminusone.mixin;

import com.npjt25.godzillaminusone.client.BreathPresence;
import com.npjt25.godzillaminusone.client.ClientFx;
import com.npjt25.godzillaminusone.client.GhidorahSky;
import com.npjt25.godzillaminusone.client.StormClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** King Ghidorah's weather (client.GhidorahSky), and his storm for whoever's under it (client.StormClient): the sky a dark grey, the clouds heavy, the daylight dimmed. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$overcastSky(Vec3 pos, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        float f = GhidorahSky.factor(partialTick);
        if (f > 0.0F) {
            cir.setReturnValue(GhidorahSky.overcast(cir.getReturnValue(), f, 0.35));
        }
        float black = ClientFx.blackRain(partialTick);
        if (black > 0.0F) {
            cir.setReturnValue(GhidorahSky.overcast(cir.getReturnValue(), 0.8F * black, 0.5));
        }
        float storm = StormClient.air(partialTick);
        if (storm > 0.0F) {
            cir.setReturnValue(StormClient.slate(cir.getReturnValue(), storm, 0.9F, (ClientLevel) (Object) this, partialTick));
        }
    }

    @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$heavyClouds(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        float f = GhidorahSky.factor(partialTick);
        if (f > 0.0F) {
            cir.setReturnValue(GhidorahSky.overcast(cir.getReturnValue(), f, 0.45));
        }
        float black = ClientFx.blackRain(partialTick);
        if (black > 0.0F) {
            cir.setReturnValue(GhidorahSky.overcast(cir.getReturnValue(), 0.8F * black, 0.5));
        }
        float storm = StormClient.air(partialTick);
        if (storm > 0.0F) {
            cir.setReturnValue(StormClient.slate(cir.getReturnValue(), storm, 0.95F, (ClientLevel) (Object) this, partialTick));
        }
    }

    /** (his breath coming: the day dims for it) */
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$breathComing(Vec3 at, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        float breath = BreathPresence.dark(partialTick);
        if (breath > 0.0F) {
            cir.setReturnValue(cir.getReturnValue().scale(1.0 - 0.7 * breath));
        }
    }

    @Inject(method = "getSkyDarken", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$dimDaylight(float partialTick, CallbackInfoReturnable<Float> cir) {
        float f = Math.max(GhidorahSky.factor(partialTick), 0.65F * StormClient.darkness(partialTick));
        f = Math.max(f, BreathPresence.dark(partialTick));
        if (f > 0.0F) {
            cir.setReturnValue(GhidorahSky.daylight(cir.getReturnValue(), f));
        }
    }
}
