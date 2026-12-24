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
 *
 * <p>A head Godzilla cut off isn't back the moment he starts: it grows out of its stump, slowly, all through it
 * (KingGhidorahEntity.regrown), and what grows is G-Ghidorah's from the start.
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
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            if (animatable.isSevered(head)) {
                regrow(clip, head.bone, Math.max(KingGhidorahEntity.regrown(t),
                        animatable.headGrowth(head, 1.0F)));        // (growing back already as he began: on from there)
            }
        }
        WingWebs.solve(this);
    }

    /** The bones of a head that change as he does (King Ghidorah's sinking away, G-Ghidorah's coming through), but for its last letter. */
    private static final String[] CHANGING = {"kghead_", "kgjaw_", "ghead_", "gjaw_"};

    /** A head that had been cut off, {@code k} of it grown back (0 to 1): thin and long at first, then filling out. */
    private void regrow(TransformationClip clip, String h, float k) {
        for (String part : CHANGING) {
            getBone(part + h).ifPresent(b -> clip.pose(b, KingGhidorahEntity.G_TRANSFORM_SECONDS, this.scratch));
        }
        getBone("gneck_" + h + "_8").ifPresent(b -> clip.pose(b, KingGhidorahEntity.G_TRANSFORM_SECONDS, this.scratch));
        getBone("neck_" + h + "_8").ifPresent(b -> {
            b.setHidden(k <= 0.0F);
            b.setChildrenHidden(k <= 0.0F);
            float wide = Math.max(0.02F, k * (0.75F + 0.25F * k));
            b.setScaleX(wide);
            b.setScaleY(wide);
            b.setScaleZ(Math.max(0.02F, (float) Math.pow(k, 0.8)));
        });
    }

    /** When in it (seconds) it was last posed, as it was last drawn (-1: not yet). */
    public float posedAt() {
        return this.posedAt;
    }
}
