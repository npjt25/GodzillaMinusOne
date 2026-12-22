package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.render.GTransformModel;
import com.npjt25.godzillaminusone.client.render.KingGhidorahRenderer;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * G-Ghidorah (0.2.0), in the game (CI's client job): King Ghidorah, then his transformation into G-Ghidorah drawn at
 * 0, 5, 10, 15 and 20 s (the client's own model, posed where the server's clock has it), G-Ghidorah taking over in his
 * place, his triple atomic breath charging and firing (three beams), G-Ghidorah from the front, side and close on his
 * heads, and his death by Minus Zero's breath (on his feet, cracks of light through him) until he blows apart.
 */
final class GGhidorahScenes {
    private static final Vec3 AT = new Vec3(3600.5, -60.0, 2000.5);
    /** Where he dies: well away from the clouds his breath left. */
    private static final Vec3 DEATH_AT = AT.add(0.0, 0.0, -600.0);
    /** How far from AT he's looked for (both places). */
    private static final double REACH = 900.0;

    private GGhidorahScenes() {
    }

    @Nullable
    private static <T extends Entity> T client(Class<T> type) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (type.isInstance(e) && !e.isRemoved() && e.position().distanceTo(AT) < REACH) {
                return type.cast(e);
            }
        }
        return null;
    }

    @Nullable
    private static GTransformModel transformModel() {
        KingGhidorahEntity king = client(KingGhidorahEntity.class);
        if (king == null || king instanceof GGhidorahEntity) {
            return null;
        }
        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(king) instanceof KingGhidorahRenderer renderer
                ? (GTransformModel) renderer.gTransform().getGeoModel() : null;
    }

    @Nullable
    private static <T extends Entity> T onServer(ServerLevel level, Class<T> type) {
        List<T> all = level.getEntitiesOfClass(type, new AABB(AT, AT).inflate(REACH));
        return all.isEmpty() ? null : all.get(0);
    }

    private static void clear(ServerLevel level) {
        level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(AT, AT).inflate(REACH)).forEach(Entity::discard);
    }

    static void script() {
        commands("time set 6000", "weather clear", "gamerule mobGriefing false",
                "kill @e[type=godzillaminusone:g_ghidorah]", "kill @e[type=godzillaminusone:king_ghidorah]");
        // (his chunks up first; and seen, and simulated, 12 chunks off: at this harness's usual 8 the fog closes in, and
        // nothing further than 128 blocks from the camera ticks)
        once("g: seeing 12 chunks", () -> {
            Minecraft.getInstance().options.renderDistance().set(12);
            Minecraft.getInstance().options.simulationDistance().set(12);
        });
        camera("g: to his ground", AT.add(45.0, 45.0, 100.0), AT.add(0.0, 42.0, 0.0), 80);
        waitTicks(60);
        // him, standing (first: his breath's clouds hang about here afterwards)
        server("g: G-Ghidorah, standing", level -> {
            GGhidorahEntity g = ModEntities.G_GHIDORAH.get().create(level);
            g.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
            g.setYBodyRot(0.0F);
            g.setYHeadRot(0.0F);
            g.setNoAi(true);
            level.addFreshEntity(g);
        });
        camera("g: front", AT.add(0.0, 45.0, 115.0), AT.add(0.0, 42.0, 0.0), 75);
        waitTicks(20);
        shot("g_ghidorah_05_front");
        camera("g: side", AT.add(-120.0, 42.0, -15.0), AT.add(0.0, 40.0, -15.0), 80);
        waitTicks(10);
        shot("g_ghidorah_06_side");
        camera("g: behind, his plates", AT.add(30.0, 75.0, -110.0), AT.add(0.0, 45.0, 0.0), 70);
        waitTicks(10);
        shot("g_ghidorah_07_back");
        camera("g: his heads", AT.add(18.0, 62.0, 60.0), AT.add(0.0, 58.0, 8.0), 50);
        waitTicks(10);
        shot("g_ghidorah_08_heads");
        server("g: him away again", GGhidorahScenes::clear);
        waitTicks(10);
        server("g: King Ghidorah, standing", level -> {
            KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
            king.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
            king.setYBodyRot(0.0F);
            king.setYHeadRot(0.0F);
            king.setNoAi(true);
            level.addFreshEntity(king);
        });
        camera("g: in front of him", AT.add(45.0, 45.0, 100.0), AT.add(0.0, 42.0, 0.0), 80);
        waitTicks(40);
        shot("g_ghidorah_00_king_ghidorah_before");
        server("g: brought to a quarter of his health: he transforms", level -> {
            KingGhidorahEntity king = onServer(level, KingGhidorahEntity.class);
            if (king != null) {
                king.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), king.getMaxHealth() * 10.0F);
            }
        });
        checkServer("g: transforming (a killing blow held at his threshold)", level -> {
            KingGhidorahEntity king = onServer(level, KingGhidorahEntity.class);
            return king != null && king.isAlive() && king.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM ? null : "not transforming";
        });
        for (float stage : new float[] {0.3F, 5.0F, 10.0F, 15.0F, 19.6F}) {
            String when = String.format("%.1f s", stage);
            until("g: the transformation at " + when + " (drawn on this client)", () -> {
                GTransformModel model = transformModel();
                return model != null && model.posedAt() >= stage;
            }, 140);
            once("g: the transformation at " + when, () -> {
                GTransformModel model = transformModel();
                if (model != null) {
                    log(String.format("g: transformation drawn at %.2f s: ghead_c scale %.2f, kghead_c %.2f, gplate_m_3 %.2f",
                            model.posedAt(), model.getBone("ghead_c").map(b -> b.getScaleX()).orElse(-1.0F),
                            model.getBone("kghead_c").map(b -> b.getScaleX()).orElse(-1.0F),
                            model.getBone("gplate_m_3").map(b -> b.getScaleX()).orElse(-1.0F)));
                }
            });
            shot("g_ghidorah_transformation_" + Math.round(stage) + "s");
        }
        until("g: G-Ghidorah in his place", () -> client(GGhidorahEntity.class) != null && client(KingGhidorahEntity.class) instanceof GGhidorahEntity, 120);
        checkServer("g: exactly one G-Ghidorah, King Ghidorah gone", level -> {
            List<KingGhidorahEntity> all = level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(AT, AT).inflate(REACH));
            return all.size() == 1 && all.get(0) instanceof GGhidorahEntity g && Math.abs(g.getHealth() - g.getMaxHealth() * 0.25F) < 2.0F ? null
                    : all.size() + " of them: " + all;
        });
        shot("g_ghidorah_01_taking_over");
        // (from behind his shoulder: his blasts are out in front of him)
        camera("g: from behind his shoulder", AT.add(-85.0, 75.0, -75.0), AT.add(0.0, 40.0, 25.0), 80);
        // his triple atomic breath: charging straight away
        until("g: charging", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isCharging() && g.getActionTicks() >= 100;
        }, 200);
        shot("g_ghidorah_02_charging");
        until("g: firing", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isFiringAtomic() && g.getActionTicks() >= 20;
        }, 120);
        shot("g_ghidorah_03_triple_breath");
        camera("g: his beams from the side", AT.add(-125.0, 45.0, -25.0), AT.add(0.0, 45.0, 10.0), 80);
        waitTicks(10);
        check("g: three beams out", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            if (g == null) {
                return "gone";
            }
            StringBuilder ends = new StringBuilder();
            for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                ends.append(head).append(' ').append(g.beamEnd(head)).append("; ");
            }
            log("g: beams end at " + ends);
            return g.isFiringAtomic() ? null : "not firing";
        });
        shot("g_ghidorah_04_triple_breath_side");
        camera("g: his beams close to", AT.add(-50.0, 62.0, 62.0), AT.add(0.0, 52.0, 45.0), 75);
        waitTicks(10);
        shot("g_ghidorah_12_beams_close");
        until("g: his beams over", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && !g.isFiringAtomic() && !g.isCharging();
        }, 200);
        waitTicks(100);
        // his death by Minus Zero's breath
        server("g: him away", GGhidorahScenes::clear);
        camera("g: to where he dies", DEATH_AT.add(100.0, 45.0, 60.0), DEATH_AT.add(0.0, 42.0, 20.0), 80);
        waitTicks(60);
        server("g: G-Ghidorah, about to die", level -> {
            GGhidorahEntity g = ModEntities.G_GHIDORAH.get().create(level);
            g.moveTo(DEATH_AT.x, DEATH_AT.y, DEATH_AT.z, 0.0F, 0.0F);
            g.setYBodyRot(0.0F);
            g.setYHeadRot(0.0F);
            g.setNoAi(true);
            level.addFreshEntity(g);
        });
        waitTicks(20);
        // (at rest: his plates black, all of them on him; his eyes)
        camera("g: at rest, his back", DEATH_AT.add(45.0, 85.0, -60.0), DEATH_AT.add(0.0, 40.0, 0.0), 65);
        waitTicks(10);
        shot("g_ghidorah_05_at_rest_back");
        camera("g: at rest, his faces", DEATH_AT.add(14.0, 72.0, 62.0), DEATH_AT.add(0.0, 66.0, 20.0), 65);
        waitTicks(10);
        shot("g_ghidorah_06_at_rest_faces");
        camera("g: back to where he dies", DEATH_AT.add(100.0, 45.0, 60.0), DEATH_AT.add(0.0, 42.0, 20.0), 80);
        // (the whole of it, for real: Minus Zero's own breath, charged and fired at him, kills him)
        server("g: Minus Zero facing him", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            zero.moveTo(DEATH_AT.x, DEATH_AT.y, DEATH_AT.z + 120.0, 180.0F, 0.0F);
            zero.setYBodyRot(180.0F);
            zero.setYHeadRot(180.0F);
            zero.skipIntro();
            level.addFreshEntity(zero);
        });
        waitTicks(10);
        // (part way through his longest roar, 17.6 s: it's to be cut as he starts to charge, not play on over it)
        server("g: Minus Zero roaring", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            if (zero != null) {
                zero.triggerAnim("action", "roar_2");
            }
        });
        waitTicks(10);
        checkServer("g: Minus Zero charges his breath at him", level -> {
            GGhidorahEntity g = onServer(level, GGhidorahEntity.class);
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return g != null && zero != null && (zero.isCharging() || zero.startBreathAt(g)) ? null : "he wouldn't: " + zero;
        });
        camera("g: his death", DEATH_AT.add(130.0, 45.0, 55.0), DEATH_AT.add(0.0, 40.0, 55.0), 90);
        waitTicks(10);
        check("g: his roar cut as he charges (on this client)", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            return zero != null && zero.isCharging() && !zero.isActionPlaying() ? null : zero == null ? "gone"
                    : "charging " + zero.isCharging() + ", an action playing " + zero.isActionPlaying();
        });
        until("g: Minus Zero's about to fire", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            return zero != null && zero.isCharging() && zero.getChargeSeconds(0.0F) >= 14.0F;
        }, 500);
        checkServer("g: all his health left", level -> {
            GGhidorahEntity g = onServer(level, GGhidorahEntity.class);
            return g != null && g.getHealth() > g.getMaxHealth() * 0.9F ? null : g == null ? "gone" : "his health " + g.getHealth();
        });
        until("g: dying on his feet, by one of Minus Zero's beams", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isDyingAtomic() && g.getActionTicks() >= 40;
        }, 160);
        checkServer("g: Minus Zero's beam held on him", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && zero.isBeamHeld() && zero.isBeamFiring() ? null : "not held";
        });
        check("g: Minus Zero's beam held, out (on this client)", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            // (out from 14.96 s into his charge)
            return zero != null && zero.isBeamHeld() && zero.getChargeSeconds(0.0F) >= 15.1F ? null
                    : zero == null ? "gone" : (zero.isBeamHeld() ? "held at " : "not held, at ") + zero.getChargeSeconds(0.0F) + " s";
        });
        double[] clip = {-1.0};
        shot("g_ghidorah_09_death_cracks");
        once("g: where his clip's held", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            clip[0] = zero == null ? -1.0 : zero.heldClipTick;
            log("g: his clip held at tick " + clip[0] + ", aim " + (zero == null ? "" : zero.getAimPitch(1.0F)));
        });
        waitTicks(70);
        shot("g_ghidorah_10_death_late");
        check("g: Minus Zero held still, his beam out, 70 ticks on", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            if (zero == null) {
                return "gone";
            }
            log("g: his clip at tick " + zero.heldClipTick + " 70 ticks on, aim " + zero.getAimPitch(1.0F));
            // (his beam's all the way out, his pose settled, from 15.3 s: tick 306)
            return zero.isBeamHeld() && !zero.isActionPlaying() && zero.heldClipTick >= 306.0 && Math.abs(zero.heldClipTick - clip[0]) < 0.01 ? null
                    : "held " + zero.isBeamHeld() + ", his clip at " + clip[0] + " then " + zero.heldClipTick;
        });
        until("g: blown apart", () -> client(GGhidorahEntity.class) == null, 120);
        checkServer("g: nothing left of him", level -> onServer(level, GGhidorahEntity.class) == null ? null : "still there");
        waitTicks(10);
        shot("g_ghidorah_11_blown_apart");
        commands("kill @e[type=godzillaminusone:g_ghidorah]", "kill @e[type=godzillaminusone:king_ghidorah]",
                "kill @e[type=godzillaminusone:godzilla_minus_zero]", "gamerule mobGriefing true");
        once("g: the camera back, seeing 8 chunks again", () -> {
            view(null, null);
            Minecraft.getInstance().options.renderDistance().set(8);
            Minecraft.getInstance().options.simulationDistance().set(8);
        });
        waitTicks(5);
    }
}
