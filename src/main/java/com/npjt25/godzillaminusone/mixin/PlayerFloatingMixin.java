package com.npjt25.godzillaminusone.mixin;

import com.npjt25.godzillaminusone.entity.BoatDecks;
import com.npjt25.godzillaminusone.entity.TakaoDecks;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Standing on the Takao's decks, or the Shinsei Maru's, with no block under them, isn't flying: nobody's thrown off the server for it (entity.TakaoDecks, entity.BoatDecks). */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PlayerFloatingMixin {
    @Inject(method = "noBlocksAround(Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"), cancellable = true)
    private void godzillaminusone$onDeck(Entity player, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && (TakaoDecks.near(player) || BoatDecks.near(player))) {
            cir.setReturnValue(false);
        }
    }
}
