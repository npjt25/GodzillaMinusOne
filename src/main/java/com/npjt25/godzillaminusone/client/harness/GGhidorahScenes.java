package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.render.GTransformModel;
import com.npjt25.godzillaminusone.client.render.KingGhidorahRenderer;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GGhidorahStrikes;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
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

    /** How many times slower than real it all goes with a shader pack on (there's no graphics card to draw it with). */
    private static final int PACE = ShotsHarness.SCENE.equals("beams") ? 5 : 1;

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
        slow(PACE);
        server("g: brought to a quarter of his health, a head cut off: he transforms, and it grows back", level -> {
            KingGhidorahEntity king = onServer(level, KingGhidorahEntity.class);
            if (king != null) {
                king.severHead(KingGhidorahEntity.Head.LEFT, KingGhidorahEntity.HEAD_REGROW_TICKS);
                king.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), king.getMaxHealth() * 10.0F);
            }
        });
        checkServer("g: transforming (a killing blow held at his threshold)", level -> {
            KingGhidorahEntity king = onServer(level, KingGhidorahEntity.class);
            return king != null && king.isAlive() && king.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM ? null : "not transforming";
        });
        for (float stage : new float[] {0.3F, 4.5F, 8.0F, 11.0F, 14.0F, 16.2F, 18.0F, 19.6F}) {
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
            // (and close to, the head that had been cut off, as it grows back)
            once("g: his stump at " + when, () -> {
                KingGhidorahEntity king = client(KingGhidorahEntity.class);
                if (king != null) {
                    Vec3 fore = Vec3.directionFromRotation(0.0F, king.yBodyRot);
                    Vec3 at = king.stump(KingGhidorahEntity.Head.LEFT).add(fore.scale(3.0)).add(0.0, 2.0, 0.0);
                    view(at.add(fore.scale(30.0)).add(fore.z * 22.0, 5.0, -fore.x * 22.0), at);
                }
            });
            shot("g_ghidorah_regrowing_" + Math.round(stage) + "s");
            camera("g: in front of him after " + when, AT.add(45.0, 45.0, 100.0), AT.add(0.0, 42.0, 0.0), 80);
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
        camera("g: his mouths", AT.add(22.0, 58.0, 78.0), AT.add(0.0, 60.0, 14.0), 50);
        once("g: ...wherever he's facing", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            Vec3 mouth = g == null ? null : g.drawnMouths[KingGhidorahEntity.Head.MIDDLE.ordinal()];
            if (mouth != null) {
                Vec3 fore = Vec3.directionFromRotation(0.0F, g.yBodyRot);
                Vec3 at = g.position().add(mouth);
                view(at.add(fore.scale(40.0)).add(-fore.z * 26.0, 2.0, fore.x * 26.0), at);
            }
        });
        shot("g_ghidorah_15_mouths_charging");
        camera("g: from behind his shoulder again", AT.add(-85.0, 75.0, -75.0), AT.add(0.0, 40.0, 25.0), 80);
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
        check("g: his heads face along their beams as he fires", () -> headsAlongBeams(-90.0));
        shot("g_ghidorah_04_triple_breath_side");
        camera("g: his beams close to", AT.add(-50.0, 62.0, 62.0), AT.add(0.0, 52.0, 45.0), 75);
        waitTicks(10);
        shot("g_ghidorah_12_beams_close");
        until("g: his beams over", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && !g.isFiringAtomic() && !g.isCharging();
        }, 200);
        slow(1);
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
        // (a bite at something small on the ground: his jaws drawn where the server bites)
        camera("g: beside his bite", DEATH_AT.add(-85.0, 30.0, 45.0), DEATH_AT.add(0.0, 28.0, 25.0), 80);
        slow(PACE);
        server("g: he bites at a pig on the ground", level -> {
            GGhidorahEntity g = onServer(level, GGhidorahEntity.class);
            net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(level);
            Vec3 at = g.locator(GGhidorahStrikes.jaws(KingGhidorahEntity.Head.MIDDLE, true)[1]);
            pig.moveTo(at.x, g.getY(), at.z, 0.0F, 0.0F);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
            g.setTarget(pig);
            g.startBite(KingGhidorahEntity.Head.MIDDLE);
        });
        until("g: his jaws shut on it", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.getAction() == GGhidorahEntity.ACTION_G_BITE && g.clipSeconds(0.0F) >= 0.6F;
        }, 80);
        shot("g_ghidorah_17_bites_the_ground");
        // (with shaders on here there may be ticks between frames: his jaws get there as he bites, whichever frame shows it)
        until("g: his jaws drawn where he bites", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            Vec3 gape = g == null || g.getAction() != GGhidorahEntity.ACTION_G_BITE ? null : g.drawnGapes[KingGhidorahEntity.Head.MIDDLE.ordinal()];
            if (gape == null) {
                return false;
            }
            double off = g.position().add(gape).distanceTo(g.locator(GGhidorahStrikes.jaws(KingGhidorahEntity.Head.MIDDLE, true)[1]));
            log(String.format("g: his jaws drawn %.1f blocks from where he bites, %.2f s into it", off, g.clipSeconds(0.0F)));
            return off < 6.0;
        }, 12);
        until("g: his bite over", () -> client(GGhidorahEntity.class) != null && !client(GGhidorahEntity.class).isBusy(), 120);
        server("g: his tails", level -> onServer(level, GGhidorahEntity.class).startWhip());
        camera("g: behind his tails", DEATH_AT.add(60.0, 45.0, -75.0), DEATH_AT.add(0.0, 12.0, -10.0), 80);
        until("g: his tails sweeping round", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.getAction() == KingGhidorahEntity.ACTION_WHIP && g.clipSeconds(0.0F) >= 0.65F;
        }, 80);
        shot("g_ghidorah_18_tail_whip");
        until("g: his whip over", () -> client(GGhidorahEntity.class) != null && !client(GGhidorahEntity.class).isBusy(), 120);
        slow(1);
        camera("g: back to where he dies", DEATH_AT.add(100.0, 45.0, 60.0), DEATH_AT.add(0.0, 42.0, 20.0), 80);
        commands("gamerule mobGriefing true");      // (the ground ripped open behind him)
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
        // (part way through his longest roar, 8.3 s: it's to be cut as he starts to charge, not play on over it)
        slow(PACE);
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
            if (g == null || zero == null) {
                return "gone";
            }
            g.startAtomicBreath(zero);
            return zero.isBreathCharging() && g.isClashing() ? null : "he wouldn't: " + zero + ", clashing " + g.isClashing();
        });
        camera("g: his death", DEATH_AT.add(130.0, 45.0, 55.0), DEATH_AT.add(0.0, 40.0, 55.0), 90);
        waitTicks(10);
        check("g: his roar cut as he charges (on this client)", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            return zero != null && zero.isCharging() && !zero.isActionPlaying() ? null : zero == null ? "gone"
                    : "charging " + zero.isCharging() + ", an action playing " + zero.isActionPlaying();
        });
        until("g: he breathes in, answering Minus Zero", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isClashing() && g.inhale(1.0F) >= 0.7F;
        }, 500);
        shot("g_ghidorah_08_breathes_in");
        checkServer("g: all his health left", level -> {
            GGhidorahEntity g = onServer(level, GGhidorahEntity.class);
            return g != null && g.getHealth() > g.getMaxHealth() * 0.9F ? null : g == null ? "gone" : "his health " + g.getHealth();
        });
        until("g: struck by Minus Zero's first beam, driven back", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isDyingAtomic() && g.getActionTicks() >= 30;
        }, 160);
        check("g: his heads look up along their beams as he's blasted", () -> headsAlongBeams(35.0));
        check("g: his beams torn up into the sky (on this client)", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            double up = g == null ? 0.0 : g.beamEnd(KingGhidorahEntity.Head.MIDDLE).y - g.beamMouth(KingGhidorahEntity.Head.MIDDLE).y;
            return g != null && g.beamsOut() && up > 40.0 ? null : "beams out " + (g != null && g.beamsOut()) + ", up " + up;
        });
        checkServer("g: Minus Zero's first beam kept on him", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && zero.isBeamKept() ? null : "not on him";
        });
        shot("g_ghidorah_09_driven_back");
        once("g: his heads, close to", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            if (g != null) {
                view(g.position().add(48.0, 62.0, 52.0), g.position().add(0.0, 64.0, 8.0));
            }
        });
        shot("g_ghidorah_16_heads_up");
        // (high up, to see the ground he's ripped open; near enough to Minus Zero that he's still sent to this client)
        camera("g: his death, further back", DEATH_AT.add(110.0, 85.0, 10.0), DEATH_AT.add(0.0, 10.0, -45.0), 90);
        until("g: the second beam", () -> {
            GGhidorahEntity g = client(GGhidorahEntity.class);
            return g != null && g.isDyingAtomic() && g.getActionTicks() >= GodzillaEntity.SURGE_TICK - GodzillaEntity.BEAM_START_TICK + 22;
        }, 200);
        shot("g_ghidorah_10_second_beam");
        checkServer("g: driven back a long way", level -> {
            GGhidorahEntity g = onServer(level, GGhidorahEntity.class);
            log("g: driven back " + (g == null ? "?" : String.format("%.1f", g.pushedFar())));
            return g != null && g.pushedFar() > 60.0 ? null : g == null ? "gone" : "only " + g.pushedFar();
        });
        until("g: blown apart", () -> client(GGhidorahEntity.class) == null, 120);
        checkServer("g: nothing left of him", level -> onServer(level, GGhidorahEntity.class) == null ? null : "still there");
        waitTicks(10);
        shot("g_ghidorah_11_blown_apart");
        // he looks down, spent, for 5 s; and roars
        until("g: Minus Zero spent, looking down", () -> client(GodzillaMinusZeroEntity.class) != null && client(GodzillaMinusZeroEntity.class).isSpent(), 200);
        during("g: his camera", 40, () -> {
            GodzillaMinusZeroEntity z = client(GodzillaMinusZeroEntity.class);
            Vec3 fore = Vec3.directionFromRotation(0.0F, z.yBodyRot);
            view(z.position().add(fore.scale(58.0)).add(-fore.z * 40.0, 44.0, fore.x * 40.0), z.position().add(0.0, 42.0, 0.0));
            return z.isSpent() ? null : "not spent any more";
        }, () -> "spent");
        shot("g_ghidorah_13_spent");
        until("g: ...and then done with that", () -> client(GodzillaMinusZeroEntity.class) != null && !client(GodzillaMinusZeroEntity.class).isSpent(), 120);
        waitTicks(GodzillaMinusZeroEntity.ROAR_SOUND_AT[2] + 20);
        shot("g_ghidorah_14_roar_3");
        slow(1);
        commands("kill @e[type=godzillaminusone:g_ghidorah]", "kill @e[type=godzillaminusone:king_ghidorah]",
                "kill @e[type=godzillaminusone:godzilla_minus_zero]", "gamerule mobGriefing true");
        once("g: the camera back, seeing 8 chunks again", () -> {
            view(null, null);
            Minecraft.getInstance().options.renderDistance().set(8);
            Minecraft.getInstance().options.simulationDistance().set(8);
        });
        waitTicks(5);
    }

    /**
     * Whether each of his heads, as it's drawn, faces the way its beam goes (within 30 degrees), and at least
     * {@code up} degrees up: null, they all do.
     */
    private static String headsAlongBeams(double up) {
        GGhidorahEntity g = client(GGhidorahEntity.class);
        if (g == null || !g.beamsOut()) {
            return g == null ? "gone" : "his beams aren't out";
        }
        // (as they were drawn, all in the same picture: a slow machine's is some ticks old, and his beams are thrown about)
        return headsAlongBeams("g", g, up, head -> {
            Vec3 end = g.drawnEnds[head.ordinal()];
            return end != null ? g.position().add(end) : g.beamEnd(head);
        });
    }

    /** The same of any King Ghidorah whose beams go to {@code ends} ({@code who}: what the log calls him). */
    static String headsAlongBeams(String who, KingGhidorahEntity g, double up, Function<KingGhidorahEntity.Head, Vec3> ends) {
        StringBuilder wrong = new StringBuilder();
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            Vec3 mouth = g.drawnMouths[head.ordinal()];
            Vec3 neck = g.drawnHeads[head.ordinal()];
            if (mouth == null || neck == null) {
                return head + " not drawn";
            }
            Vec3 facing = mouth.subtract(neck).normalize();
            Vec3 beam = ends.apply(head).subtract(g.position().add(mouth)).normalize();
            double off = Math.toDegrees(Math.acos(Mth.clamp(facing.dot(beam), -1.0, 1.0)));
            double raised = Math.toDegrees(Math.asin(Mth.clamp(facing.y, -1.0, 1.0)));
            String is = String.format("%s faces %.0f degrees up, its beam goes %.0f up, %.0f apart", head, raised,
                    Math.toDegrees(Math.asin(Mth.clamp(beam.y, -1.0, 1.0))), off);
            log(who + ": " + is);
            if (off > 30.0 || raised < up) {
                wrong.append(is).append("; ");
            }
        }
        return wrong.length() == 0 ? null : wrong.toString();
    }
}
