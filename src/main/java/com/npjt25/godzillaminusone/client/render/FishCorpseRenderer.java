package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.entity.FishCorpseEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** A dead fish, drawn by its own kind's renderer (so whatever it was, it still is): held still, and turned over. */
public class FishCorpseRenderer extends EntityRenderer<FishCorpseEntity> {
    public FishCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FishCorpseEntity corpse, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Entity fish = corpse.fish();
        if (fish == null) {
            return;
        }
        float age = Math.max(0.0F, corpse.age(partialTick));
        float luck = corpse.luck() * 100.0F;
        float twitch = Mth.clamp(1.0F - age / FishCorpseEntity.TWITCHES, 0.0F, 1.0F);
        float over = Mth.clamp((age - FishCorpseEntity.TWITCHES) / (FishCorpseEntity.ROLLED - FishCorpseEntity.TWITCHES), 0.0F, 1.0F);
        over = over * over * (3.0F - 2.0F * over);
        // its tail beats fast as it twitches, and never again
        fish.tickCount = (int) (Math.min(age, FishCorpseEntity.TWITCHES) * 3.0F);
        float half = corpse.getBbHeight() * 0.5F;
        poseStack.pushPose();
        poseStack.translate(0.0F, half + over * 0.03F * Mth.sin(age * 0.06F + luck), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-corpse.getYRot() + over * (25.0F * Mth.sin(age * 0.007F + luck) + 90.0F * Mth.sin(luck))));
        poseStack.mulPose(Axis.ZP.rotationDegrees(over * (180.0F + 14.0F * Mth.sin(luck * 1.7F) + 5.0F * Mth.sin(age * 0.045F + luck * 2.0F))
                + twitch * 25.0F * Mth.sin(age * 1.9F + luck)));
        poseStack.mulPose(Axis.XP.rotationDegrees(over * (12.0F * Mth.cos(luck * 2.3F) + 4.0F * Mth.sin(age * 0.037F + luck))));
        poseStack.translate(0.0F, -half, 0.0F);
        drawn(fish).render(fish, 0.0F, 0.0F, poseStack, buffer, packedLight);
        poseStack.popPose();
    }

    @SuppressWarnings("unchecked")
    private EntityRenderer<Entity> drawn(Entity fish) {
        return (EntityRenderer<Entity>) this.entityRenderDispatcher.getRenderer(fish);
    }

    @Override
    public ResourceLocation getTextureLocation(FishCorpseEntity corpse) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
