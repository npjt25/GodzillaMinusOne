package com.npjt25.godzillaminusone.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.state.BoneSnapshot;

import javax.annotation.Nullable;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ghidorah's transformation into King Ghidorah, as tools/make_transformation.py baked it: every bone's channels over
 * the minute (animations/entity/ghidorah_transformation.animation.json, GeckoLib's own format, its keys taken straight
 * between) and when each bone's own cubes aren't drawn (transformation/ghidorah_transformation_hidden.json: the
 * wyvern's parts once they're shed, his before they've come through), with the points its effects come from and where
 * each of the wyvern's parts is shed. Read once, on first use; posed at any moment of it ({@link #pose}), by the
 * server's clock, not GeckoLib's (whoever sees it, from whenever, sees it where it is).
 */
public final class TransformationClip {
    public static final ResourceLocation ANIMATION = GodzillaMinusOne.id("animations/entity/ghidorah_transformation.animation.json");
    public static final ResourceLocation HIDDEN = GodzillaMinusOne.id("transformation/ghidorah_transformation_hidden.json");
    public static final String CLIP = "animation.ghidorah_transformation.transform";

    /** One channel: its keys' times (seconds) and values (three to a key). */
    private record Track(float[] times, float[] values) {
        void sample(float t, float[] out) {
            float[] ts = this.times;
            int n = ts.length;
            if (t <= ts[0] || n == 1) {
                System.arraycopy(this.values, 0, out, 0, 3);
                return;
            }
            if (t >= ts[n - 1]) {
                System.arraycopy(this.values, (n - 1) * 3, out, 0, 3);
                return;
            }
            int i = Arrays.binarySearch(ts, t);
            if (i >= 0) {
                System.arraycopy(this.values, i * 3, out, 0, 3);
                return;
            }
            int hi = -i - 1;
            int lo = hi - 1;
            float f = (t - ts[lo]) / (ts[hi] - ts[lo]);
            for (int k = 0; k < 3; k++) {
                out[k] = Mth.lerp(f, this.values[lo * 3 + k], this.values[hi * 3 + k]);
            }
        }
    }

    private record Channels(@Nullable Track rotation, @Nullable Track position, @Nullable Track scale, float[][] hidden) {
    }

    /** A point its effects come from over the minute: [t, x, y, z] (seconds; model units, the model's space). */
    public record Point(float[] times, float[] xyz) {
        public float[] at(float t) {
            int n = this.times.length;
            int i = 0;
            while (i < n - 1 && this.times[i + 1] <= t) {
                i++;
            }
            if (i >= n - 1) {
                return new float[] {this.xyz[(n - 1) * 3], this.xyz[(n - 1) * 3 + 1], this.xyz[(n - 1) * 3 + 2]};
            }
            float f = Mth.clamp((t - this.times[i]) / (this.times[i + 1] - this.times[i]), 0.0F, 1.0F);
            return new float[] {Mth.lerp(f, this.xyz[i * 3], this.xyz[i * 3 + 3]), Mth.lerp(f, this.xyz[i * 3 + 1], this.xyz[i * 3 + 4]),
                    Mth.lerp(f, this.xyz[i * 3 + 2], this.xyz[i * 3 + 5])};
        }
    }

    /** One of the wyvern's parts shed: when (seconds), its middle and half its size (model units). */
    public record Shed(float time, float x, float y, float z, float hx, float hy, float hz) {
    }

    private static final float[][] NONE = new float[0][];
    @Nullable
    private static TransformationClip instance;
    private static boolean failed;

    private final Map<String, Channels> bones = new HashMap<>();
    private final Map<String, Point> points = new HashMap<>();
    private final List<Shed> sheds = new ArrayList<>();
    private final float[] strikes;
    private final float length;

    private TransformationClip(JsonObject anims, JsonObject hidden) {
        this(anims, CLIP, hidden);
    }

    private TransformationClip(JsonObject anims, String clipName, JsonObject hidden) {
        JsonObject clip = anims.getAsJsonObject("animations").getAsJsonObject(clipName);
        this.length = clip.get("animation_length").getAsFloat();
        JsonObject spans = hidden.has("hidden") ? hidden.getAsJsonObject("hidden") : new JsonObject();
        JsonObject bonesJson = clip.getAsJsonObject("bones");
        java.util.Set<String> names = new java.util.HashSet<>(bonesJson.keySet());
        names.addAll(spans.keySet());
        for (String name : names) {
            JsonObject b = bonesJson.has(name) ? bonesJson.getAsJsonObject(name) : new JsonObject();
            float[][] h = NONE;
            if (spans.has(name)) {
                JsonArray arr = spans.getAsJsonArray(name);
                h = new float[arr.size()][];
                for (int i = 0; i < arr.size(); i++) {
                    JsonArray span = arr.get(i).getAsJsonArray();
                    h[i] = new float[] {span.get(0).getAsFloat(), span.get(1).getAsFloat()};
                }
            }
            this.bones.put(name, new Channels(track(b, "rotation"), track(b, "position"), track(b, "scale"), h));
        }
        JsonObject pts = hidden.has("points") ? hidden.getAsJsonObject("points") : new JsonObject();
        for (String name : pts.keySet()) {
            JsonArray arr = pts.getAsJsonArray(name);
            float[] ts = new float[arr.size()];
            float[] xyz = new float[arr.size() * 3];
            for (int i = 0; i < arr.size(); i++) {
                JsonArray p = arr.get(i).getAsJsonArray();
                ts[i] = p.get(0).getAsFloat();
                for (int k = 0; k < 3; k++) {
                    xyz[i * 3 + k] = p.get(k + 1).getAsFloat();
                }
            }
            this.points.put(name, new Point(ts, xyz));
        }
        for (JsonElement e : hidden.has("sheds") ? hidden.getAsJsonArray("sheds") : new JsonArray()) {
            JsonArray a = e.getAsJsonArray();
            this.sheds.add(new Shed(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat(),
                    a.get(4).getAsFloat(), a.get(5).getAsFloat(), a.get(6).getAsFloat()));
        }
        JsonArray s = hidden.has("strikes") ? hidden.getAsJsonArray("strikes") : new JsonArray();
        this.strikes = new float[s.size()];
        for (int i = 0; i < s.size(); i++) {
            this.strikes[i] = s.get(i).getAsFloat();
        }
    }

    @Nullable
    private static Track track(JsonObject bone, String channel) {
        if (!bone.has(channel)) {
            return null;
        }
        JsonObject keys = bone.getAsJsonObject(channel);
        List<Map.Entry<String, JsonElement>> entries = new ArrayList<>(keys.entrySet());
        entries.sort((a, b) -> Float.compare(Float.parseFloat(a.getKey()), Float.parseFloat(b.getKey())));
        float[] times = new float[entries.size()];
        float[] values = new float[entries.size() * 3];
        for (int i = 0; i < entries.size(); i++) {
            times[i] = Float.parseFloat(entries.get(i).getKey());
            // a key is [x, y, z], or GeckoLib's longer {"post": [x, y, z], "lerp_mode": ...} (King Ghidorah's clip, a key
            // every 0.1 s: straight between them is as good as its curve)
            JsonElement key = entries.get(i).getValue();
            JsonArray v = key.isJsonObject() ? key.getAsJsonObject().getAsJsonArray("post") : key.getAsJsonArray();
            for (int k = 0; k < 3; k++) {
                values[i * 3 + k] = v.get(k).getAsFloat();
            }
        }
        return new Track(times, values);
    }

    /** The clip, read on first use (null if it couldn't be: said once, in the log). */
    @Nullable
    public static TransformationClip get() {
        if (instance == null && !failed) {
            try {
                instance = new TransformationClip(read(ANIMATION), read(HIDDEN));
            } catch (Exception e) {
                failed = true;
                GodzillaMinusOne.LOGGER.error("Couldn't read Ghidorah's transformation", e);
            }
        }
        return instance;
    }

    /** (0.2.0) King Ghidorah's transformation into G-Ghidorah (tools/make_g_ghidorah.py), baked as this is. */
    public static final ResourceLocation G_ANIMATION = GodzillaMinusOne.id("animations/entity/king_ghidorah_g_transformation.animation.json");
    public static final String G_CLIP = "animation.king_ghidorah.transform_g_ghidorah";
    @Nullable
    private static TransformationClip gInstance;
    private static boolean gFailed;

    /** King Ghidorah's transformation into G-Ghidorah, read on first use (null if it couldn't be: said once). */
    @Nullable
    public static TransformationClip gTransform() {
        if (gInstance == null && !gFailed) {
            try {
                gInstance = new TransformationClip(read(G_ANIMATION), G_CLIP, new JsonObject());
            } catch (Exception e) {
                gFailed = true;
                GodzillaMinusOne.LOGGER.error("Couldn't read King Ghidorah's transformation into G-Ghidorah", e);
            }
        }
        return gInstance;
    }

    private static JsonObject read(ResourceLocation location) throws java.io.IOException {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            throw new java.io.FileNotFoundException(location.toString());
        }
        try (Reader reader = resource.get().openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    public float length() {
        return this.length;
    }

    public float[] strikes() {
        return this.strikes;
    }

    @Nullable
    public Point point(String name) {
        return this.points.get(name);
    }

    public List<Shed> sheds() {
        return this.sheds;
    }

    /** Whether a bone's own cubes are drawn at t (seconds). */
    public boolean shown(String bone, float t) {
        Channels c = this.bones.get(bone);
        if (c == null) {
            return true;
        }
        for (float[] span : c.hidden) {
            if (t >= span[0] && t < span[1]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Pose a bone as it is at t (seconds), as GeckoLib would from these keys (its rotation added to its rest's, x and y
     * turned the other way; its position and scale as they are); a bone the clip doesn't move at its rest. Its own
     * cubes shown or not ({@link #shown}); its children's their own business.
     */
    public void pose(GeoBone bone, float t, float[] scratch) {
        BoneSnapshot rest = bone.getInitialSnapshot();
        Channels c = this.bones.get(bone.getName());
        float rx = 0.0F;
        float ry = 0.0F;
        float rz = 0.0F;
        if (c != null && c.rotation != null) {
            c.rotation.sample(t, scratch);
            rx = scratch[0];
            ry = scratch[1];
            rz = scratch[2];
        }
        bone.setRotX(rest.getRotX() + (float) Math.toRadians(-rx));
        bone.setRotY(rest.getRotY() + (float) Math.toRadians(-ry));
        bone.setRotZ(rest.getRotZ() + (float) Math.toRadians(rz));
        if (c != null && c.position != null) {
            c.position.sample(t, scratch);
            bone.setPosX(scratch[0]);
            bone.setPosY(scratch[1]);
            bone.setPosZ(scratch[2]);
        } else {
            bone.setPosX(0.0F);
            bone.setPosY(0.0F);
            bone.setPosZ(0.0F);
        }
        if (c != null && c.scale != null) {
            c.scale.sample(t, scratch);
            bone.setScaleX(scratch[0]);
            bone.setScaleY(scratch[1]);
            bone.setScaleZ(scratch[2]);
        } else {
            bone.setScaleX(1.0F);
            bone.setScaleY(1.0F);
            bone.setScaleZ(1.0F);
        }
        boolean shown = c == null || shown(bone.getName(), t);
        bone.setHidden(!shown);
        bone.setChildrenHidden(false);
    }
}
