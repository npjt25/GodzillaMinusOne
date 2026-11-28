package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Ghidorah's model (tools/make_wyvern.py: geo, texture and animations). The meteor it arrives in is part of it (the
 * meteor bone and the slabs under it), shown only in its entrance.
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
    }
}
