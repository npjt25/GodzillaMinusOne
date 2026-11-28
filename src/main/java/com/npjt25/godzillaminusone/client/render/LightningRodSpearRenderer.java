package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.entity.LightningRodSpearEntity;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A thrown Lightning Rod Spear: its item model (models/item/lightning_rod_spear.json: the copper lightning rod up its
 * +y, the dark shaft below), turned so that it points the way it flies, point first.
 */
public class LightningRodSpearRenderer extends EntityRenderer<LightningRodSpearEntity> {
    private final ItemRenderer items;

    public LightningRodSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(LightningRodSpearEntity spear, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        // (as an arrow's: its yaw, then its pitch, here with the model's +y, not +x, along its flight)
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, spear.yRotO, spear.getYRot()) - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, spear.xRotO, spear.getXRot()) - 90.0F));
        this.items.renderStatic(new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get()), ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, spear.level(), spear.getId());
        poseStack.popPose();
        super.render(spear, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LightningRodSpearEntity spear) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
