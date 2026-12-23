package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.entity.LiftedBlocksEntity;
import net.minecraft.client.renderer.LightTexture;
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
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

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
        poseStack.mulPose(Axis.of(new Vector3f((float) Math.cos(piece.phase()), 0.0F, (float) Math.sin(piece.phase())))
                .rotationDegrees(piece.tilt(age)));
        poseStack.translate(-s / 2.0, -s / 2.0, -s / 2.0);
        List<Layer> layers = this.drawn.computeIfAbsent(piece, p -> layers(p, view));
        int lit = LightTexture.pack(view.block, view.sky);
        for (Layer layer : layers) {
            layer.draw(poseStack.last(), buffers.getBuffer(layer.type), lit);
        }
        poseStack.popPose();
        super.render(piece, yaw, partialTick, poseStack, buffers, light);
    }

    /**
     * What a piece looks like, worked out once (its faces, their shading and colours, layer by layer): there may be well
     * over a hundred of them in the air, each of up to 64 blocks.
     */
    private final Map<LiftedBlocksEntity, List<Layer>> drawn = new WeakHashMap<>();

    private List<Layer> layers(LiftedBlocksEntity piece, View view) {
        int s = LiftedBlocksEntity.SIZE;
        Map<RenderType, Layer> layers = new LinkedHashMap<>();
        PoseStack poseStack = new PoseStack();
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
                                layers.computeIfAbsent(RenderTypeHelper.getMovingBlockRenderType(type), Layer::new), true, random, seed, OverlayTexture.NO_OVERLAY,
                                ModelData.EMPTY, type);
                    }
                    poseStack.popPose();
                }
            }
        }
        return List.copyOf(layers.values());
    }

    /** One layer of a piece: its corners as the block renderer gives them, and drawn again wherever it is. */
    private static final class Layer implements VertexConsumer {
        /** x, y, z, red, green, blue, alpha, u, v, normal x, y, z. */
        private static final int EACH = 12;

        final RenderType type;
        private float[] corners = new float[EACH * 256];
        private int size;
        /** (the corner being given, a part at a time) */
        private final float[] next = new float[EACH];

        Layer(RenderType type) {
            this.type = type;
        }

        void draw(PoseStack.Pose pose, VertexConsumer out, int light) {
            Vector3f at = new Vector3f();
            Vector3f normal = new Vector3f();
            float[] c = this.corners;
            for (int i = 0; i < this.size; i += EACH) {
                pose.pose().transformPosition(c[i], c[i + 1], c[i + 2], at);
                normal.set(c[i + 9], c[i + 10], c[i + 11]).mul(pose.normal());
                out.vertex(at.x, at.y, at.z, c[i + 3], c[i + 4], c[i + 5], c[i + 6], c[i + 7], c[i + 8], OverlayTexture.NO_OVERLAY, light,
                        normal.x, normal.y, normal.z);
            }
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            this.next[0] = (float) x;
            this.next[1] = (float) y;
            this.next[2] = (float) z;
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            this.next[3] = red / 255.0F;
            this.next[4] = green / 255.0F;
            this.next[5] = blue / 255.0F;
            this.next[6] = alpha / 255.0F;
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.next[7] = u;
            this.next[8] = v;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            this.next[9] = x;
            this.next[10] = y;
            this.next[11] = z;
            return this;
        }

        @Override
        public void endVertex() {
            if (this.size + EACH > this.corners.length) {
                this.corners = java.util.Arrays.copyOf(this.corners, this.corners.length * 2);
            }
            System.arraycopy(this.next, 0, this.corners, this.size, EACH);
            this.size += EACH;
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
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
