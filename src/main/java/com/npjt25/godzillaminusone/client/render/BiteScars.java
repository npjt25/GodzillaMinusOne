package com.npjt25.godzillaminusone.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The scars King Ghidorah's jaws leave on Godzilla Minus Zero (GodzillaMinusZeroEntity.scars), laid over his hide:
 * models/decals/godzilla_minus_zero_scars.json has, for each scar, the pieces of each of his bones it's on
 * (tools/make_bite_scars.py), drawn with the bone, wherever that's moved to.
 */
final class BiteScars {
    static final ResourceLocation TEXTURE = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_scars.png");
    private static final ResourceLocation MESH = GodzillaMinusOne.id("models/decals/godzilla_minus_zero_scars.json");

    /** By scar, by bone: quads of {normal x, y, z, then four corners' x, y, z, u, v}, in sixteenths of a block. */
    private static List<Map<String, float[][]>> scars;

    private BiteScars() {
    }

    private static List<Map<String, float[][]>> scars() {
        if (scars == null) {
            List<Map<String, float[][]>> read = new ArrayList<>();
            try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(MESH)) {
                for (JsonElement scar : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("scars")) {
                    Map<String, float[][]> bones = new HashMap<>();
                    JsonObject byBone = scar.getAsJsonObject();
                    for (String bone : byBone.keySet()) {
                        JsonArray quads = byBone.getAsJsonArray(bone);
                        float[][] out = new float[quads.size()][];
                        for (int i = 0; i < out.length; i++) {
                            JsonArray q = quads.get(i).getAsJsonArray();
                            out[i] = new float[q.size()];
                            for (int k = 0; k < out[i].length; k++) {
                                out[i][k] = q.get(k).getAsFloat();
                            }
                        }
                        bones.put(bone, out);
                    }
                    read.add(bones);
                }
            } catch (Exception e) {
                GodzillaMinusOne.LOGGER.error("Couldn't read Godzilla Minus Zero's scars", e);
            }
            scars = read;
        }
        return scars;
    }

    /** What of his first {@code count} scars is on this bone ({@code poseStack} at the bone, as its cubes are drawn). */
    static void draw(PoseStack poseStack, String bone, int count, VertexConsumer buffer, int light) {
        List<Map<String, float[][]>> all = scars();
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normals = poseStack.last().normal();
        Vector3f normal = new Vector3f();
        for (int s = 0; s < Math.min(count, all.size()); s++) {
            float[][] quads = all.get(s).get(bone);
            if (quads == null) {
                continue;
            }
            for (float[] q : quads) {
                normals.transform(q[0], q[1], q[2], normal).normalize();
                for (int v = 3; v + 4 < q.length; v += 5) {
                    buffer.vertex(pose, q[v] / 16.0F, q[v + 1] / 16.0F, q[v + 2] / 16.0F).color(1.0F, 1.0F, 1.0F, 1.0F)
                            .uv(q[v + 3], q[v + 4]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                            .normal(normal.x(), normal.y(), normal.z()).endVertex();
                }
            }
        }
    }
}
