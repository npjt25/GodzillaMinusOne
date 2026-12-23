package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;

/**
 * G-Ghidorah's model (tools/make_g_ghidorah.py: geo/entity/g_ghidorah.geo.json, his texture and his animations, King
 * Ghidorah's and his own). Everything King Ghidorah's model does (his heads' minds of their own, his membranes), and as
 * he fires his triple atomic breath each head is thrown about by its own beam's recoil: turned and pitched (its neck's
 * top with it) to where its beam is going now (GGhidorahEntity.drawnBeamEnd, the server's), each on its own: so too, driven back by
 * Minus Zero's breath, up into the sky.
 */
public class GGhidorahModel extends KingGhidorahModel {
    public GGhidorahModel() {
        super(GodzillaMinusOne.id("g_ghidorah"));
    }

    @Override
    protected void aimAlongBeams(KingGhidorahEntity entity, float partialTick) {
        if (!(entity instanceof GGhidorahEntity g) || !g.beamsOut()) {
            return;
        }
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            if (!g.isSevered(head)) {
                face(g, head, g.drawnBeamEnd(head, partialTick).subtract(neckEnd(g, head, partialTick)), 1.0F, partialTick);
            }
        }
    }
}
