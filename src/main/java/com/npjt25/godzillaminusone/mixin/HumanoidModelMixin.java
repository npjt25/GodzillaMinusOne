package com.npjt25.godzillaminusone.mixin;

import com.npjt25.godzillaminusone.client.GunnerPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Shinsei Maru's gunner holds her gun, whatever the game would have had them doing with their arms (client.GunnerPose). */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void godzillaminusone$holdTheGun(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch,
                                             CallbackInfo ci) {
        GunnerPose.pose((HumanoidModel<?>) (Object) this, entity, ageInTicks);
    }
}
