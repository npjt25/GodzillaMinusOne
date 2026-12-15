package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.entity.GhidorahMeteor;
import com.npjt25.godzillaminusone.entity.MeteorEntity;
import com.npjt25.godzillaminusone.entity.MeteorShape;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Ghidorah's meteor coming down (entity.MeteorEntity): the very rock that lands, block for block (MeteorShape, from
 * its seed and size, laid out on the world's grid just as GhidorahMeteor sets its blocks down), drawn as one mesh of its
 * outside faces in its own blocks' textures, tumbling as it falls, its leading face white-hot and the rest of it lit by
 * its burning. The mesh is built off the render thread the first time it's wanted (a coarser one too, for far off).
 */
public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
    /** Built meshes, by meteor (a few at most). */
    private static final Map<Key, Meshes> MESHES = new LinkedHashMap<>(4, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Meshes> eldest) {
            return size() > 4;
        }
    };
    /** Farther than this, the coarse mesh. */
    private static final double COARSE_FROM = 220.0;

    private record Key(long seed, double scale, float yaw) {
    }

    private static final class Meshes {
        CompletableFuture<Mesh> fine;
        CompletableFuture<Mesh> coarse;
    }

    /**
     * Its outside faces: per face, its four corners (x, y, z, relative to where the meteor lands) and its normal, in
     * {@code pos} (15 floats a face) and its texture's corners in {@code uv} (4 floats a face).
     */
    private record Mesh(float[] pos, float[] uv, int faces) {
    }

    public MeteorRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(MeteorEntity entity, Frustum frustum, double x, double y, double z) {
        return true; // (it's huge and far from where it stands for most of its fall)
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(MeteorEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(MeteorEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        Vec3 offset = entity.offset(partialTick);
        Vec3 cam = this.entityRenderDispatcher.camera.getPosition();
        double distance = cam.distanceTo(entity.position().add(offset));
        Mesh mesh = mesh(entity, distance > COARSE_FROM);
        if (mesh == null) {
            return;
        }
        MeteorShape shape = entity.shape();
        float yaw = entity.meteorYaw();
        double cx = MeteorShape.worldX(0.0, shape.centerZ(), yaw);
        double cy = shape.centerY();
        double cz = MeteorShape.worldZ(0.0, shape.centerZ(), yaw);
        Vec3 heading = entity.heading();
        double progress = entity.progress(partialTick);
        boolean landed = progress >= 1.0;

        poseStack.pushPose();
        poseStack.translate(offset.x + cx, offset.y + cy, offset.z + cz);
        // tumbling end over end about the level line across its fall
        double ax = -heading.z;
        double az = heading.x;
        double al = Math.sqrt(ax * ax + az * az);
        if (al > 1.0E-4) {
            poseStack.mulPose(new Quaternionf().rotationAxis(entity.tumble(partialTick) * Mth.DEG_TO_RAD, (float) (ax / al), 0.0F, (float) (az / al)));
        }
        poseStack.translate(-cx, -cy, -cz);
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normals = poseStack.last().normal();

        // its rock: burning, lit by its own fire while it falls; as the world lights it once it's down
        int light = landed ? packedLight : LightTexture.FULL_BRIGHT;
        float hx = (float) heading.x, hy = (float) heading.y, hz = (float) heading.z;
        VertexConsumer rock = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        float[] p = mesh.pos;
        float[] uv = mesh.uv;
        for (int f = 0; f < mesh.faces; f++) {
            int o = f * 15;
            float nx = p[o + 12], ny = p[o + 13], nz = p[o + 14];
            float lead = nx * hx + ny * hy + nz * hz;
            float r, g, b;
            if (landed) {
                r = g = b = 1.0F;
            } else if (lead > 0.3F) {
                r = 1.0F;
                g = 0.78F;
                b = 0.55F;
            } else {
                float k = 0.55F + 0.25F * Math.max(0.0F, ny);
                r = k;
                g = k * 0.85F;
                b = k * 0.75F;
            }
            int t = f * 4;
            corner(rock, pose, normals, p, o, 0, r, g, b, uv[t], uv[t + 2], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 1, r, g, b, uv[t], uv[t + 3], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 2, r, g, b, uv[t + 1], uv[t + 3], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 3, r, g, b, uv[t + 1], uv[t + 2], light, nx, ny, nz);
        }

        // the heat on its leading face, brighter the lower it comes
        if (!landed) {
            float heat = (float) (0.35 + 0.65 * progress);
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            for (int f = 0; f < mesh.faces; f++) {
                int o = f * 15;
                float nx = p[o + 12], ny = p[o + 13], nz = p[o + 14];
                float lead = nx * hx + ny * hy + nz * hz;
                if (lead <= 0.05F) {
                    continue;
                }
                float k = heat * Math.min(1.0F, lead * 1.4F);
                float r = 1.0F, g = 0.55F + 0.35F * k, b = 0.2F + 0.4F * k * k;
                for (int c = 0; c < 4; c++) {
                    int q = o + c * 3;
                    glow.vertex(pose, p[q] + nx * 0.05F, p[q + 1] + ny * 0.05F, p[q + 2] + nz * 0.05F).color(r, g, b, 0.55F * k).endVertex();
                }
            }
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    private static void corner(VertexConsumer out, Matrix4f pose, Matrix3f normals, float[] p, int o, int c, float r, float g, float b,
                               float u, float v, int light, float nx, float ny, float nz) {
        int q = o + c * 3;
        out.vertex(pose, p[q], p[q + 1], p[q + 2]).color(r, g, b, 1.0F).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(normals, nx, ny, nz).endVertex();
    }

    /** Its mesh (fine, or {@code coarse}), or null while it's still being built. */
    private static Mesh mesh(MeteorEntity entity, boolean coarse) {
        Key key = new Key(entity.seed(), entity.scale(), entity.meteorYaw());
        Meshes meshes = MESHES.computeIfAbsent(key, k -> new Meshes());
        if (meshes.coarse == null) {
            TextureAtlasSprite[] sprites = sprites();
            MeteorShape shape = entity.shape();
            meshes.coarse = CompletableFuture.supplyAsync(() -> build(shape, key.yaw(), 3, sprites), Util.backgroundExecutor());
            meshes.fine = meshes.coarse.thenApplyAsync(m -> build(shape, key.yaw(), 1, sprites), Util.backgroundExecutor());
        }
        Mesh fine = meshes.fine.getNow(null);
        if (!coarse && fine != null) {
            return fine;
        }
        Mesh rough = meshes.coarse.getNow(null);
        return rough != null ? rough : fine;
    }

    /** Each of its blocks' textures (the face a block breaks into: its side, near enough), by MeteorShape's codes. */
    private static TextureAtlasSprite[] sprites() {
        TextureAtlasSprite[] sprites = new TextureAtlasSprite[MeteorShape.M_HOLLOW + 1];
        boolean omm = com.npjt25.godzillaminusone.Config.METEOR_OH_MY_METEORS_ROCK.get();
        for (int code = 1; code < MeteorShape.M_HOLLOW; code++) {
            sprites[code] = Minecraft.getInstance().getBlockRenderer().getBlockModel(GhidorahMeteor.block(code, 0.5, omm)).getParticleIcon();
        }
        return sprites;
    }

    /**
     * Its outside faces, on the world's grid as its blocks will lie ({@code step} blocks to a cell: 1, block for
     * block). A face is drawn where a block of it meets the open air (its hollow counts as filled: it's hidden).
     */
    private static Mesh build(MeteorShape shape, float yaw, int step, TextureAtlasSprite[] sprites) {
        double a = yaw * Mth.DEG_TO_RAD;
        double cos = Math.abs(Math.cos(a));
        double sin = Math.abs(Math.sin(a));
        double cz = shape.centerZ();
        double hx = cos * shape.reachX() + sin * (shape.reachZ() + Math.abs(cz));
        double hz = sin * shape.reachX() + cos * (shape.reachZ() + Math.abs(cz));
        int nx = (int) Math.ceil(hx / step);
        int nz = (int) Math.ceil(hz / step);
        int y0 = (int) Math.floor((shape.centerY() - shape.reachY()) / step);
        int y1 = (int) Math.ceil((shape.centerY() + shape.reachY()) / step);
        int sx = 2 * nx + 1, sy = y1 - y0 + 1, sz = 2 * nz + 1;
        byte[] grid = new byte[sx * sy * sz];
        for (int i = 0; i < sx; i++) {
            double wx = (i - nx) * step;
            for (int k = 0; k < sz; k++) {
                double wz = (k - nz) * step;
                double lx = MeteorShape.localX(wx, wz, yaw);
                double lz = MeteorShape.localZ(wx, wz, yaw);
                for (int j = 0; j < sy; j++) {
                    double ly = (j + y0) * step + 0.5;
                    grid[(i * sy + j) * sz + k] = (byte) shape.at(lx, ly, lz);
                }
            }
        }
        float[] pos = new float[15 * 4096];
        float[] uv = new float[4 * 4096];
        int faces = 0;
        float h = step * 0.5F;
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int i = 0; i < sx; i++) {
            for (int j = 0; j < sy; j++) {
                for (int k = 0; k < sz; k++) {
                    int code = grid[(i * sy + j) * sz + k];
                    if (code == MeteorShape.M_AIR || code == MeteorShape.M_HOLLOW) {
                        continue;
                    }
                    TextureAtlasSprite sprite = sprites[Math.min(code, sprites.length - 1)];
                    if (sprite == null) {
                        continue;
                    }
                    float x = (i - nx) * step;
                    float y = (j + y0) * step + h;
                    float z = (k - nz) * step;
                    for (int[] d : dirs) {
                        int ni = i + d[0], nj = j + d[1], nk = k + d[2];
                        boolean open = ni < 0 || nj < 0 || nk < 0 || ni >= sx || nj >= sy || nk >= sz
                                || grid[(ni * sy + nj) * sz + nk] == MeteorShape.M_AIR;
                        if (!open) {
                            continue;
                        }
                        if (faces * 15 + 15 > pos.length) {
                            pos = java.util.Arrays.copyOf(pos, pos.length * 2);
                            uv = java.util.Arrays.copyOf(uv, uv.length * 2);
                        }
                        face(pos, faces * 15, x, y, z, h, d);
                        int t = faces * 4;
                        uv[t] = sprite.getU0();
                        uv[t + 1] = sprite.getU1();
                        uv[t + 2] = sprite.getV0();
                        uv[t + 3] = sprite.getV1();
                        faces++;
                    }
                }
            }
        }
        return new Mesh(pos, uv, faces);
    }

    /** A cube's face (half size {@code h}, about x y z) toward {@code d}, its corners anticlockwise seen from outside. */
    private static void face(float[] out, int o, float x, float y, float z, float h, int[] d) {
        // two axes across the face, so that (u × v) points along d
        float[] u, v;
        if (d[0] != 0) {
            u = new float[]{0, 0, -d[0]};
            v = new float[]{0, 1, 0};
        } else if (d[1] != 0) {
            u = new float[]{1, 0, 0};
            v = new float[]{0, 0, -d[1]};
        } else {
            u = new float[]{d[2], 0, 0};
            v = new float[]{0, 1, 0};
        }
        float cx = x + d[0] * h, cy = y + d[1] * h, cz = z + d[2] * h;
        float[][] corners = {{-1, 1}, {-1, -1}, {1, -1}, {1, 1}};
        for (int c = 0; c < 4; c++) {
            float a = corners[c][0] * h, b = corners[c][1] * h;
            out[o + c * 3] = cx + u[0] * a + v[0] * b;
            out[o + c * 3 + 1] = cy + u[1] * a + v[1] * b;
            out[o + c * 3 + 2] = cz + u[2] * a + v[2] * b;
        }
        out[o + 12] = d[0];
        out[o + 13] = d[1];
        out[o + 14] = d[2];
    }
}
