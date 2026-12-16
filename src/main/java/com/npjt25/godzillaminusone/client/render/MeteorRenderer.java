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
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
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

        // its rock: black, scorched, lit by its own fire while it falls (its leading side molten, a dull red-orange);
        // as the world lights it once it's down
        int light = landed ? packedLight : LightTexture.FULL_BRIGHT;
        float hx = (float) heading.x, hy = (float) heading.y, hz = (float) heading.z;
        VertexConsumer rock = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        float[] p = mesh.pos;
        float[] uv = mesh.uv;
        float heat = (float) (0.45 + 0.55 * progress);
        for (int f = 0; f < mesh.faces; f++) {
            int o = f * 15;
            float nx = p[o + 12], ny = p[o + 13], nz = p[o + 14];
            float lead = nx * hx + ny * hy + nz * hz;
            float r, g, b;
            if (landed) {
                r = g = b = 1.0F;
            } else if (lead > 0.25F) {
                float k = heat * Math.min(1.0F, (lead - 0.25F) * 2.0F);
                r = 0.22F + 0.78F * k;
                g = 0.14F + 0.30F * k;
                b = 0.10F + 0.04F * k;
            } else {
                r = 0.16F;
                g = 0.14F;
                b = 0.13F;
            }
            int t = f * 4;
            corner(rock, pose, normals, p, o, 0, r, g, b, uv[t], uv[t + 2], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 1, r, g, b, uv[t], uv[t + 3], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 2, r, g, b, uv[t + 1], uv[t + 3], light, nx, ny, nz);
            corner(rock, pose, normals, p, o, 3, r, g, b, uv[t + 1], uv[t + 2], light, nx, ny, nz);
        }
        poseStack.popPose();

        // on fire: flames licking up all over its leading side and streaming off behind it (the game's own fire,
        // drawn as it draws a burning mob's, only meteor-sized)
        if (!landed) {
            double size = Math.max(shape.ox, shape.oz);
            Vec3 center = offset.add(cx, cy, cz);
            Vec3 camLocal = cam.subtract(entity.getPosition(partialTick));
            flames(entity, poseStack, buffers.getBuffer(Sheets.cutoutBlockSheet()), center, heading, size, camLocal,
                    entity.tickCount + partialTick, progress);
        }
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    /**
     * Its fire: tongues of the game's fire sprite, upright and turned to face the camera, over its leading side (where
     * it's hottest), and smaller ones streaming off behind it, flickering. Each is placed from the meteor's own seed,
     * so the same ones burn on it from frame to frame.
     */
    private static void flames(MeteorEntity entity, PoseStack poseStack, VertexConsumer out, Vec3 center, Vec3 heading, double size,
                               Vec3 cam, float time, double progress) {
        TextureAtlasSprite[] fire = {ModelBakery.FIRE_0.sprite(), ModelBakery.FIRE_1.sprite()};
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normals = poseStack.last().normal();
        java.util.Random random = new java.util.Random(entity.seed() * 31L + 7L);
        float grow = (float) (0.7 + 0.5 * progress);
        // over it, mostly on its leading side
        for (int i = 0; i < 22; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize()
                    .add(heading.scale(0.9)).normalize();
            Vec3 at = center.add(dir.scale(size * (0.55 + 0.25 * random.nextDouble())));
            double w = size * (0.45 + 0.35 * random.nextDouble()) * grow;
            double flicker = 1.0 + 0.18 * Math.sin(time * (0.9 + random.nextDouble()) + i * 1.7);
            tongue(out, pose, normals, fire[i & 1], at, w, w * 1.7 * flicker, cam);
        }
        // streaming off behind it, smaller as they go
        for (int j = 0; j < 10; j++) {
            double back = size * (0.9 + j * 0.55);
            Vec3 at = center.subtract(heading.scale(back)).add((random.nextDouble() - 0.5) * size * 0.9,
                    (random.nextDouble() - 0.5) * size * 0.5, (random.nextDouble() - 0.5) * size * 0.9);
            double w = size * (0.7 - j * 0.055) * grow;
            if (w <= 0.5) {
                break;
            }
            double flicker = 1.0 + 0.25 * Math.sin(time * 1.3 + j * 2.3);
            tongue(out, pose, normals, fire[j & 1], at, w, w * 1.9 * flicker, cam);
        }
    }

    /** One upright tongue of fire, {@code w} wide and {@code h} tall, its foot at {@code at}, turned to the camera. */
    private static void tongue(VertexConsumer out, Matrix4f pose, Matrix3f normals, TextureAtlasSprite sprite, Vec3 at, double w, double h,
                               Vec3 cam) {
        double dx = cam.x - at.x;
        double dz = cam.z - at.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1.0E-3) {
            return;
        }
        // (across the line to the camera, on the level)
        float rx = (float) (-dz / d * w * 0.5);
        float rz = (float) (dx / d * w * 0.5);
        float nx = (float) (dx / d), nz = (float) (dz / d);
        float x = (float) at.x, y = (float) at.y, z = (float) at.z, top = (float) (at.y + h);
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        int light = LightTexture.FULL_BRIGHT;
        flameCorner(out, pose, normals, x - rx, y, z - rz, u1, v1, light, nx, nz);
        flameCorner(out, pose, normals, x + rx, y, z + rz, u0, v1, light, nx, nz);
        flameCorner(out, pose, normals, x + rx, top, z + rz, u0, v0, light, nx, nz);
        flameCorner(out, pose, normals, x - rx, top, z - rz, u1, v0, light, nx, nz);
    }

    private static void flameCorner(VertexConsumer out, Matrix4f pose, Matrix3f normals, float x, float y, float z, float u, float v,
                                    int light, float nx, float nz) {
        out.vertex(pose, x, y, z).color(1.0F, 1.0F, 1.0F, 1.0F).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(normals, nx, 0.0F, nz).endVertex();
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
