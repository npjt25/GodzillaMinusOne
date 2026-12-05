package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Ghidorah's model (tools/make_wyvern.py: geo, texture and animations). The meteor it arrives in is part of it (the
 * meteor bone and the slabs under it), shown only in its entrance. Its wing membranes are stretched over its wings as
 * it's drawn (WingWebs).
 */
public class GhidorahModel extends DefaultedEntityGeoModel<GhidorahEntity> {
    public GhidorahModel() {
        super(GodzillaMinusOne.id("ghidorah"));
    }

    @Override
    public void setCustomAnimations(GhidorahEntity entity, long instanceId, AnimationState<GhidorahEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        boolean meteor = entity.inEntrance();
        getBone("meteor").ifPresent(b -> b.setHidden(!meteor));
        // its wing membranes stretched over its wings as they are now (whatever the animation, or a blend between two)
        WingWebs.solve(this);
    }
}
