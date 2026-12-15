package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Ghidorah turning into King Ghidorah (tools/make_transformation.py): one model with both of them in it, the wyvern's
 * bones ("w_" and its own names, at King Ghidorah's scale, so the size it is) and his, on one texture. Not animated by
 * GeckoLib's controllers: every frame each bone is posed from the baked minute where the server's clock has it
 * ({@link GhidorahEntity#transformationSeconds}, TransformationClip), its own cubes shown or not as it's shed or has
 * come through; then both sets of wing membranes are stretched over their wings as they are (WingWebs).
 */
public class GhidorahTransformationModel extends GeoModel<GhidorahEntity> {
    private static final ResourceLocation MODEL = GodzillaMinusOne.id("geo/entity/ghidorah_transformation.geo.json");
    private static final ResourceLocation TEXTURE = GodzillaMinusOne.id("textures/entity/ghidorah_transformation.png");
    /** The wyvern's bones' names, in it. */
    public static final String WYVERN = "w_";

    private final float[] scratch = new float[3];
    /** When in it (seconds) it was last posed: last drawn at (the harness). */
    private float posedAt = -1.0F;

    @Override
    public ResourceLocation getModelResource(GhidorahEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GhidorahEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(GhidorahEntity animatable) {
        return TransformationClip.ANIMATION;
    }

    @Override
    public void handleAnimations(GhidorahEntity animatable, long instanceId, AnimationState<GhidorahEntity> animationState) {
        TransformationClip clip = TransformationClip.get();
        if (clip == null) {
            return;
        }
        float t = animatable.transformationSeconds(Minecraft.getInstance().getFrameTime());
        this.posedAt = t;
        for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            clip.pose((GeoBone) bone, t, this.scratch);
        }
        WingWebs.solve(this);
        WingWebs.solve(this, WYVERN);
    }

    /** When in it (seconds) it was last posed, as it was last drawn (-1: not yet). */
    public float posedAt() {
        return this.posedAt;
    }
}
