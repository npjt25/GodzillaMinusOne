package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * King Ghidorah turning into G-Ghidorah (tools/make_g_ghidorah.py): one model holding both of them (his own bones,
 * what's his alone on bones of its own, kghead_*, back_spikes and so on, and G-Ghidorah's on his, ghead_*, gplate_* and
 * so on), in King Ghidorah's golden texture (GTransformRenderer brings G-Ghidorah's in over it, part by part). Not
 * animated by GeckoLib's controllers: every frame each bone is posed from the baked transformation where the server's
 * clock has it (KingGhidorahEntity.gTransformSeconds, TransformationClip.gTransform): G-Ghidorah's parts growing out
 * of him as King Ghidorah's sink away; then his wing membranes stretched over his wings as they are (WingWebs).
 */
public class GTransformModel extends GeoModel<KingGhidorahEntity> {
    private static final ResourceLocation MODEL = GodzillaMinusOne.id("geo/entity/king_ghidorah_g_transformation.geo.json");
    private static final ResourceLocation TEXTURE = GodzillaMinusOne.id("textures/entity/king_ghidorah_g_transformation.png");

    private final float[] scratch = new float[3];
    /** When in it (seconds) it was last posed (-1: not yet): the harness. */
    private float posedAt = -1.0F;

    @Override
    public ResourceLocation getModelResource(KingGhidorahEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(KingGhidorahEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(KingGhidorahEntity animatable) {
        return TransformationClip.G_ANIMATION;
    }

    @Override
    public void handleAnimations(KingGhidorahEntity animatable, long instanceId, AnimationState<KingGhidorahEntity> animationState) {
        TransformationClip clip = TransformationClip.gTransform();
        if (clip == null) {
            return;
        }
        float t = animatable.gTransformSeconds(Minecraft.getInstance().getFrameTime());
        this.posedAt = t;
        for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            clip.pose((GeoBone) bone, t, this.scratch);
        }
        WingWebs.solve(this);
    }

    /** When in it (seconds) it was last posed, as it was last drawn (-1: not yet). */
    public float posedAt() {
        return this.posedAt;
    }
}
