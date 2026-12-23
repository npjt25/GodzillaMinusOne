package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.entity.LiftedBlocksEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/**
 * A piece of a street floating in King Ghidorah's anti-gravity beam (LiftedBlocksEntity): its blocks as they were in the
 * world, only the faces that show, tilted and turning slowly.
 */
public class LiftedBlocksRenderer extends EntityRenderer<LiftedBlocksEntity> {
    private final BlockRenderDispatcher blocks;

    public LiftedBlocksRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(LiftedBlocksEntity piece, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        int s = LiftedBlocksEntity.SIZE;
        View view = new View(piece);
        double age = Math.max(0.0, piece.age(partialTick));
        poseStack.pushPose();
        // about its own middle
        poseStack.translate(0.0, s / 2.0, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(piece.turned(age)));
        poseStack.mulPose(Axis.of(new org.joml.Vector3f((float) Math.cos(piece.phase()), 0.0F, (float) Math.sin(piece.phase())))
                .rotationDegrees(piece.tilt(age)));
        poseStack.translate(-s / 2.0, -s / 2.0, -s / 2.0);
        RandomSource random = RandomSource.create();
        for (int x = 0; x < s; x++) {
            for (int y = 0; y < s; y++) {
                for (int z = 0; z < s; z++) {
                    BlockState state = piece.block(x, y, z);
                    if (state.isAir() || state.getRenderShape() != RenderShape.MODEL) {
                        continue;
                    }
                    BlockPos at = new BlockPos(x, y, z);
                    BakedModel model = this.blocks.getBlockModel(state);
                    long seed = state.getSeed(at);
                    poseStack.pushPose();
                    poseStack.translate(x, y, z);
                    for (RenderType type : model.getRenderTypes(state, RandomSource.create(seed), ModelData.EMPTY)) {
                        this.blocks.getModelRenderer().tesselateBlock(view, model, state, at, poseStack,
                                buffers.getBuffer(RenderTypeHelper.getMovingBlockRenderType(type)), true, random, seed, OverlayTexture.NO_OVERLAY,
                                ModelData.EMPTY, type);
                    }
                    poseStack.popPose();
                }
            }
        }
        poseStack.popPose();
        super.render(piece, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LiftedBlocksEntity piece) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    /** Its blocks by themselves (0 to 3 each way, air round them), lit as it is where it floats. */
    private static final class View implements BlockAndTintGetter {
        private final LiftedBlocksEntity piece;
        private final Level level;
        private final BlockPos at;
        private final int sky;
        private final int block;

        View(LiftedBlocksEntity piece) {
            this.piece = piece;
            this.level = piece.level();
            Vec3 middle = piece.position().add(0.0, LiftedBlocksEntity.SIZE / 2.0, 0.0);
            this.at = BlockPos.containing(middle);
            this.sky = this.level.getBrightness(LightLayer.SKY, this.at);
            // (lit up by the beam it's floating in)
            this.block = Math.max(this.level.getBrightness(LightLayer.BLOCK, this.at), piece.isFalling() ? 0 : 9);
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return this.level.getShade(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return this.level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            return this.level.getBlockTint(this.at, resolver);
        }

        @Override
        public int getBrightness(LightLayer layer, BlockPos pos) {
            return layer == LightLayer.SKY ? this.sky : this.block;
        }

        @Override
        public int getRawBrightness(BlockPos pos, int darken) {
            return Math.max(this.block, this.sky - darken);
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return this.piece.block(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return this.level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return this.level.getMinBuildHeight();
        }
    }
}
