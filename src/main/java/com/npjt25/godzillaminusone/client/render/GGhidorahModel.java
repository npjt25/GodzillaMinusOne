package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LivingMotion;
import net.minecraft.util.Mth;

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

    private static final String[] HEADS = {"c", "r", "l"};

    /**
     * ...and what his body does of itself, over King Ghidorah's: leaning forward under his own weight, breathing hard, his
     * necks, jaws, wings and tails jerking now and then with the energy in him (GGhidorahEntity's habits); worse, all of it,
     * the nearer the end of him he is, and stumbling for a while after his breath.
     */
    @Override
    protected void live(KingGhidorahEntity entity, LivingMotion m, float partial) {
        super.live(entity, m, partial);
        double t = entity.tickCount + partial;
        double free = 1.0 - m.weight(KingGhidorahEntity.BUSY, partial);
        if (free <= 0.0) {
            return;
        }
        double worn = m.weight(KingGhidorahEntity.WORN, partial);
        double spent = m.weight(KingGhidorahEntity.SPENT, partial);
        double standing = free * (1.0 - m.weight(KingGhidorahEntity.FLYING, partial));

        // his breath: slow and heavy, quicker and deeper as he wears out, his shoulders after it
        double hard = Math.max(worn, spent);
        double breath = Math.sin(t * 0.09) * (1.0 - hard) + Math.sin(t * 0.21) * hard;
        double deep = free * (0.5 + 0.9 * hard);
        double totter = m.habit(GGhidorahEntity.OFF_BALANCE, partial) * standing;
        double over = (m.which(GGhidorahEntity.OFF_BALANCE, 2) == 0 ? 1.0 : -1.0) * totter;
        // his steps uneven after his breath: he comes down harder on one foot
        double limp = 0.0;
        if (entity instanceof GGhidorahEntity && spent > 0.0 && entity.walkAnimation.isMoving()) {
            limp = spent * standing * Math.max(0.0, Math.sin(Mth.TWO_PI * entity.walkClock(partial) / KingGhidorahEntity.WALK_TICKS));
        }
        double lean = 4.0 * standing + 3.0 * spent * standing;
        turn("torso", lean + 1.2 * deep * breath + 2.0 * totter + 2.5 * limp, 0.0, 6.0 * over + 3.5 * limp);
        turn("chest", 1.8 * deep * Math.sin(t * (hard > 0.5 ? 0.21 : 0.09) - 0.7), 0.0, -2.0 * over);
        double swell = 0.012 * deep * breath;
        getBone("chest").ifPresent(b -> {
            b.setScaleX((float) (b.getScaleX() * (1.0 + swell)));
            b.setScaleZ((float) (b.getScaleZ() * (1.0 + swell)));
            b.resetStateChanges();
        });

        double twitch = m.habit(GGhidorahEntity.NECK_TWITCH, partial) * free;
        int twitching = m.which(GGhidorahEntity.NECK_TWITCH, 3);
        double jaw = m.habit(GGhidorahEntity.JAW_OPENS, partial) * free;
        int opening = m.which(GGhidorahEntity.JAW_OPENS, 3);
        double shake = m.habit(GGhidorahEntity.HEAD_SHAKE, partial) * free * (1.0 - 0.7 * m.through(GGhidorahEntity.HEAD_SHAKE, partial));
        int shaking = m.which(GGhidorahEntity.HEAD_SHAKE, 3);
        for (int k = 0; k < 3; k++) {
            String h = HEADS[k];
            double jerk = k == twitching ? twitch * Math.sin(t * 2.3) : 0.0;
            for (int seg = 1; seg <= 8; seg++) {
                // (his heads kept level over his lean)
                turn("neck_" + h + "_" + seg, -lean / 8.0 + 2.6 * jerk * (seg % 2 == 0 ? 1.0 : -0.6), 2.2 * jerk + 1.6 * over, 0.0);
            }
            double shaken = k == shaking ? shake * Math.sin(t * 1.25) : 0.0;
            turn("head_" + h, 5.0 * jerk, 16.0 * shaken, 9.0 * shaken);
            turn("jaw_" + h, (k == opening ? 17.0 * jaw : 0.0) + standing * hard * (5.0 + 3.0 * breath), 0.0, 0.0);
        }

        // his wings: a membrane drawn tight for a moment, both unsteady as he comes to the end; put out to catch himself
        double tight = m.habit(GGhidorahEntity.WEB_TIGHTENS, partial) * free;
        int which = m.which(GGhidorahEntity.WEB_TIGHTENS, 2);
        double unsteady = Math.max(0.0, worn - 0.5) * 2.0 * free;
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_r" : "_l";
            double sign = side == 0 ? 1.0 : -1.0;
            double draw = side == which ? tight : 0.0;
            double shiver = unsteady * LivingMotion.wander(t, 13.0, side * 2.0) + 0.25 * draw * Math.sin(t * 2.1);
            turn("wing_finger1" + s, 0.0, 0.0, sign * (-5.0 * draw + 2.0 * shiver));
            turn("wing_finger3" + s, 0.0, 0.0, sign * (5.0 * draw + 2.0 * shiver));
            turn("wing_shoulder" + s, 0.0, 0.0, sign * (0.8 * deep * breath * standing + 3.0 * shiver + 5.0 * Math.max(0.0, sign * over)));
            // (each tail bearing down to steady him, by turns, and dragged behind as he tires)
            double bears = standing * (1.5 + 1.5 * LivingMotion.wander(t, 70.0, side * 1.7) + 2.0 * hard) - 4.0 * totter * (side == 0 ? 1.0 : -1.0);
            for (int i = 1; i <= 3; i++) {
                turn("tail" + s + "_" + i, bears * (i == 1 ? 0.6 : -0.3), 0.0, 0.0);
            }
        }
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
