package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What King Ghidorah's anti-gravity beams have opened (AntiGravityFieldEntity): wisps of bright blue light twisting up
 * round everything floating there (EnergyBeams.wisps), growing as it opens, gone soon after he's slammed it all down.
 */
public class AntiGravityFieldRenderer extends EntityRenderer<AntiGravityFieldEntity> {
    /** How high the light reaches (blocks). */
    private static final float HIGH = 50.0F;

    public AntiGravityFieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(AntiGravityFieldEntity field, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float opening = Mth.clamp(field.age(partialTick) / 30.0F, 0.0F, 1.0F);
        float closing = Mth.clamp(1.0F - field.sinceLetGo(partialTick) / 12.0F, 0.0F, 1.0F);
        float k = opening * (2.0F - opening) * closing;
        if (k <= 0.02F) {
            return;
        }
        Vec3 origin = field.getPosition(partialTick);
        float time = field.level().getGameTime() % 24000L + partialTick;
        EnergyBeams beams = new EnergyBeams(poseStack, buffers, origin);
        beams.wisps(field.radius(), HIGH, time, k, field.getId());
        beams.blueFlare(new Vec3(0.0, 1.5, 0.0), field.radius() * 0.75F * k, 0.45F * k);
    }

    @Override
    public ResourceLocation getTextureLocation(AntiGravityFieldEntity field) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
