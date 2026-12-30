package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.client.render.GhidorahRenderer;
import com.npjt25.godzillaminusone.client.render.GhidorahTransformationModel;
import com.npjt25.godzillaminusone.entity.FlightRhythm;
import com.npjt25.godzillaminusone.entity.GhidorahEncounter;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LightningRodSpearEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heardSince;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.untilServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Ghidorah's encounter, played through in the game (CI's client job): the world's first Ghidorah coming down in its
 * meteor (falling, struck, breaking out, revealed), flying and banking, landing, its lightning (where the client draws
 * its mouth, against where the server fires from), its size beside Godzilla Minus One and two columns 45 and 50 blocks
 * tall, brought down to half its health out of the air and pinned struggling, arrows shrugged off, the Lightning Rod
 * Spear (refused at half, thrown below it), its execution, a strike of its ritual, and the King Ghidorah that rises.
 */
final class WyvernScenes {
    private static final Vec3 AT = new Vec3(2000.5, -60.0, 2000.5);

    private WyvernScenes() {
    }

    @Nullable
    private static GhidorahEntity client() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof GhidorahEntity g && !g.isRemoved()) {
                return g;
            }
        }
        return null;
    }

    /** The model its corpse is drawn with as it turns into King Ghidorah, as this client last drew it. */
    @Nullable
    private static GhidorahTransformationModel transformationModel() {
        GhidorahEntity g = client();
        if (g == null) {
            return null;
        }
        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(g) instanceof GhidorahRenderer renderer
                ? (GhidorahTransformationModel) renderer.transformation().getGeoModel() : null;
    }

    /** How many of these bones were drawn (not hidden), as the model was last posed. */
    private static int drawn(GhidorahTransformationModel model, String... bones) {
        int n = 0;
        for (String bone : bones) {
            n += model.getBone(bone).map(b -> b.isHidden() ? 0 : 1).orElse(0);
        }
        return n;
    }

    /**
     * Its corpse turning into King Ghidorah (ghidorahTransformation), at each of the stages its minute is checked at:
     * on to each by its ritual's clock (the server's), drawn there on this client (posed where that clock has it), how
     * many heads and tails it has drawn then logged; one head and one tail at its start, three heads and two tails
     * before the end. Then the last strike, and he rises (after this, as before).
     */
    private static void transformation() {
        checkServer("wyvern: its corpse turning into King Ghidorah", level -> {
            GhidorahEntity g = onServer(level);
            return g != null && g.isTransforming() ? null : "not turning into him";
        });
        camera("wyvern: its transformation", AT.add(58.0, 34.0, 70.0), AT.add(0.0, 18.0, 0.0), 75);
        for (float stage : new float[] {0.0F, 10.0F, 18.0F, 28.0F, 34.0F, 40.0F, 45.0F, 52.0F, 58.0F}) {
            String when = (int) stage + " s";
            act("transformation: on to " + when, g -> g.setRitualTicks(Math.max(0, GhidorahEntity.ritualTickOf(Math.round(stage * 20.0F)) - 6)));
            until("transformation: " + when + " (drawn on this client)", () -> {
                GhidorahTransformationModel model = transformationModel();
                return model != null && model.posedAt() >= stage - 0.05F && model.posedAt() < stage + 1.5F;
            }, 80);
            once("transformation: " + when + ": its heads and tails", () -> {
                GhidorahTransformationModel model = transformationModel();
                if (model != null) {
                    log(String.format("wyvern: transformation at %.2f s: %d heads drawn, %d tails", model.posedAt(),
                            drawn(model, "w_head", "head_c", "head_l", "head_r"), drawn(model, "w_tail_1", "tail_r_1", "tail_l_1")));
                }
            });
            if (stage == 0.0F || stage == 58.0F) {
                int heads = stage == 0.0F ? 1 : 3;
                int tails = stage == 0.0F ? 1 : 2;
                check("transformation: " + heads + " head(s) and " + tails + " tail(s) at " + when, () -> {
                    GhidorahTransformationModel model = transformationModel();
                    if (model == null) {
                        return "not drawn";
                    }
                    int h = drawn(model, "w_head", "head_c", "head_l", "head_r");
                    int t = drawn(model, "w_tail_1", "tail_r_1", "tail_l_1");
                    return h == heads && t == tails ? null : h + " heads and " + t + " tails drawn at " + model.posedAt() + " s";
                });
            }
            shot("ghidorah_transformation_" + (int) stage + "s");
        }
    }

    @Nullable
    private static GhidorahEntity onServer(ServerLevel level) {
        List<GhidorahEntity> all = level.getEntitiesOfClass(GhidorahEntity.class, new AABB(AT, AT).inflate(400.0, 400.0, 400.0));
        return all.isEmpty() ? null : all.get(0);
    }

    private static void act(String label, java.util.function.Consumer<GhidorahEntity> action) {
        server(label, level -> {
            GhidorahEntity g = onServer(level);
            if (g != null) {
                action.accept(g);
            }
        });
    }

    private static void face(GhidorahEntity g, Vec3 at) {
        g.teleportTo(at.x, at.y, at.z);
        g.setYRot(0.0F);
        g.setYBodyRot(0.0F);
        g.setYHeadRot(0.0F);
        g.setDeltaMovement(Vec3.ZERO);
    }

    static void script() {
        commands("time set 6000", "weather clear", "gamerule mobGriefing false", "kill @e[type=godzillaminusone:ghidorah]");
        server("wyvern: a world that hasn't seen its meteor", level -> GhidorahEncounter.get(level.getServer()).reset());
        meteor();
        flight();
        lightning();
        moods();
        scale();
        broughtDown();
        execution();
        commands("kill @e[type=godzillaminusone:ghidorah]", "kill @e[type=godzillaminusone:king_ghidorah]",
                "kill @e[type=godzillaminusone:lightning_rod_spear]", "kill @e[type=minecraft:pig]", "gamerule mobGriefing true");
        once("wyvern: the camera back", () -> view(null, null));
        waitTicks(5);
    }

    // ------------------------------------------------------------------ its meteor
    private static void meteor() {
        // (seeing far for it: at this harness's usual 8 chunks the fog closes in at 128 blocks, and the meteor comes from
        // 180 blocks off)
        once("wyvern: seeing 16 chunks for its meteor", () -> Minecraft.getInstance().options.renderDistance().set(16));
        camera("wyvern: the sky its meteor comes from", AT.add(60.0, 15.0, 90.0), AT.add(0.0, 70.0, -50.0), 85);
        waitTicks(40);
        int[] since = {0};
        once("wyvern: the time", () -> since[0] = now());
        // (its own model's meteor, as it was: entity.GhidorahMeteor's has its own scenes, FallenStarScenes)
        server("wyvern: Ghidorah's Meteor Entrance off", level -> com.npjt25.godzillaminusone.Config.METEOR_ENTRANCE.set(false));
        server("wyvern: spawned from its egg", level -> {
            GhidorahEntity g = ModEntities.GHIDORAH.get().spawn(level, BlockPos.containing(AT), MobSpawnType.SPAWN_EGG);
            if (g != null) {
                g.setScripted(true);
                face(g, AT);
            }
        });
        until("wyvern: its meteor coming down (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.inEntrance();
        }, 100);
        checkServer("wyvern: the world's first, in its meteor (server)", level -> {
            GhidorahEntity g = onServer(level);
            GhidorahEncounter e = GhidorahEncounter.get(level.getServer());
            return g != null && g.phase() == GhidorahEntity.Phase.ENTRANCE && g.getUUID().equals(e.meteorBoss()) ? null
                    : "phase " + (g == null ? "none" : g.phase());
        });
        waitTicks(20);
        check("wyvern: its meteor in view as it comes down", () -> {
            GhidorahEntity g = client();
            if (g == null) {
                return "gone";
            }
            int age = g.phaseAge(0.0F);
            double k = Math.pow(Math.max(0, age - 4) / (double) GhidorahEntity.ENTRANCE_IMPACT, 1.6);   // (the clip's, 4 ticks behind)
            Vec3 m = GhidorahEntity.METEOR_FROM.scale(1.0 - k).add(0.0, GhidorahEntity.METEOR_SUNK * k + 30.0, 0.0);
            Vec3 at = g.position().add(g.local(new Vec3(m.x, m.y, -m.z).scale(GhidorahEntity.UNIT)));
            Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 look = new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector());
            double away = at.distanceTo(eye);
            double off = Math.toDegrees(Math.acos(Math.min(1.0, at.subtract(eye).normalize().dot(look))));
            float fog = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F;
            log(String.format("wyvern: its meteor %d ticks down: %.0f blocks up, %.0f from the camera, %.0f degrees off its view; fog at %.0f",
                    age, at.y - g.getY(), away, off, fog));
            return away < fog * 0.95 && off < 40.0 ? null : "out of sight: " + Math.round(away) + " blocks away, " + Math.round(off) + " degrees off";
        });
        shot("ghidorah_meteor_falling_high");
        waitTicks(25);
        shot("ghidorah_meteor_descent");
        until("wyvern: its meteor strikes", () -> {
            GhidorahEntity g = client();
            return g != null && g.phaseAge(0.0F) >= GhidorahEntity.ENTRANCE_IMPACT + 4;
        }, 120);
        shot("ghidorah_meteor_impact");
        once("wyvern: seeing 8 chunks again", () -> Minecraft.getInstance().options.renderDistance().set(8));
        checkServer("wyvern: held where it struck, unhurt", level -> {
            GhidorahEntity g = onServer(level);
            if (g == null) {
                return "gone";
            }
            float health = g.getHealth();
            boolean hurt = g.hurt(level.damageSources().generic(), 50.0F);
            double off = g.position().distanceTo(AT.add(0.0, g.getY() - AT.y, 0.0));
            log(String.format("wyvern: in its meteor: hurt %b, health %.0f of %.0f, %.2f blocks from where it struck", hurt, g.getHealth(),
                    g.getMaxHealth(), off));
            return !hurt && g.getHealth() == health && off < 0.01 ? null : "hurt " + hurt + ", moved " + off;
        });
        camera("wyvern: breaking out", AT.add(50.0, 14.0, 80.0), AT.add(0.0, 18.0, 0.0), 80);
        until("wyvern: breaking out", () -> {
            GhidorahEntity g = client();
            return g != null && g.phaseAge(0.0F) >= 150;
        }, 120);
        shot("ghidorah_meteor_breakout");
        until("wyvern: its head out", () -> {
            GhidorahEntity g = client();
            return g != null && g.phaseAge(0.0F) >= 190;
        }, 80);
        shot("ghidorah_meteor_dragging_free");
        camera("wyvern: revealed", AT.add(38.0, 12.0, 95.0), AT.add(0.0, 32.0, -10.0), 80);
        until("wyvern: revealed, roaring, lightning in its jaws", () -> {
            GhidorahEntity g = client();
            return g != null && g.phaseAge(0.0F) >= GhidorahEntity.ENTRANCE_FLICKER_FROM + 6;
        }, 120);
        shot("ghidorah_meteor_reveal");
        untilServer("wyvern: it takes off after its entrance", level -> {
            GhidorahEntity g = onServer(level);
            return g != null && g.phase() == GhidorahEntity.Phase.TAKEOFF;
        }, 120);
        check("wyvern: its entrance's sounds heard", () -> {
            log("wyvern: sounds of its entrance: " + heardSince(since[0]));
            return heard(since[0], "ghidorah.entrance_roar").isEmpty() ? "no roar" : heard(since[0], "king_ghidorah.earth_crack").isEmpty()
                    ? "no crack" : null;
        });
        waitTicks(10);
        shot("ghidorah_takeoff");
        server("wyvern: Ghidorah's Meteor Entrance back on", level -> com.npjt25.godzillaminusone.Config.METEOR_ENTRANCE.set(true));
    }

    // ------------------------------------------------------------------ flying
    private static void flight() {
        untilServer("wyvern: flying", level -> {
            GhidorahEntity g = onServer(level);
            return g != null && g.phase() == GhidorahEntity.Phase.AIR;
        }, 120);
        check("wyvern: its take-off roar heard (its own pack's)", () -> heard(0, "ghidorah.roar_take_off").isEmpty() ? "not heard" : null);
        // (from inside its circle: wherever it is on it, it's in this client's tracking range, ~128 blocks)
        Vec3 eye = AT.add(0.0, 30.0, 40.0);
        camera("wyvern: circling", eye, AT.add(0.0, 60.0, -60.0), 90);
        float[] roll = {0.0F};
        during("wyvern: banking into its turns (on this client)", 80, () -> {
            GhidorahEntity g = client();
            if (g != null) {
                roll[0] = Math.max(roll[0], Math.abs(g.getRoll()));
            }
            return null;
        }, () -> "banked up to " + roll[0] + " degrees");
        check("wyvern: it banked into its turns", () -> roll[0] > 3.0F ? null : "it didn't bank (" + roll[0] + " degrees)");
        until("wyvern: in view, flying past", () -> {
            GhidorahEntity g = client();
            if (g == null) {
                return false;
            }
            Vec3 to = g.position().add(0.0, 15.0, 0.0).subtract(eye).normalize();
            Vec3 look = AT.add(0.0, 60.0, -60.0).subtract(eye).normalize();
            return to.dot(look) > Math.cos(Math.toRadians(28.0));
        }, 400);
        shot("ghidorah_flying");
        WingChecks.hold("wyvern: its wing membranes on its wings, flying", GhidorahEntity.class, 60, () -> follow(new Vec3(70.0, -24.0, 6.0)));
        // its wings as it flies on: beating up and down through level, gliding on them spread (not held up on edge)
        WingChecks.level("wyvern: its wings as it flies", GhidorahEntity.class, 240, () -> follow(new Vec3(-60.0, 30.0, 40.0)),
                g -> g.flightClip().clip);
        until("wyvern: gliding (on this client)", () -> {
            GhidorahEntity g = client();
            if (g != null) {
                follow(new Vec3(-60.0, 30.0, 40.0));
            }
            FlightRhythm.Clip c = g == null ? null : g.flightClip();
            return (c == FlightRhythm.Clip.GLIDE || c == FlightRhythm.Clip.BANK_LEFT || c == FlightRhythm.Clip.BANK_RIGHT)
                    && g.flightClipTicks() > 15;
        }, 300);
        shot("ghidorah_gliding");
        until("wyvern: beating its wings (on this client)", () -> {
            GhidorahEntity g = client();
            if (g != null) {
                follow(new Vec3(-60.0, 30.0, 40.0));
            }
            return g != null && g.flightClip() == FlightRhythm.Clip.FLAP && g.flightClipTicks() > 25;
        }, 400);
        shot("ghidorah_flapping");
        // its body as it flies, close by: from below it, off its left side, and from above and behind (its back whole
        // from its shoulders to its hips, its spines standing on it)
        alongside("wyvern: alongside it, below", new Vec3(70.0, -24.0, 6.0));
        shot("ghidorah_flying_body_below");
        alongside("wyvern: above it, behind", new Vec3(28.0, 58.0, -46.0));
        shot("ghidorah_flying_body_above");
        once("wyvern: the camera back (flying)", () -> view(null, null));
        checkServer("wyvern: flying at Boss Flight Speed", level -> {
            GhidorahEntity g = onServer(level);
            double v = g == null ? -1 : g.getDeltaMovement().horizontalDistance();
            log(String.format("wyvern: flying %.3f blocks a tick at Boss Flight Speed %d%% (its speed %.3f)", v,
                    Config.BOSS_FLIGHT_SPEED.get(), g == null ? -1 : g.flightSpeed()));
            return g != null && Math.abs(v - g.flightSpeed()) < 0.05 ? null : "flying " + v;
        });
        act("wyvern: comes down", GhidorahEntity::land);
        untilServer("wyvern: landed", level -> {
            GhidorahEntity g = onServer(level);
            return g != null && g.phase() == GhidorahEntity.Phase.GROUND;
        }, 700);
    }

    /** The camera kept by it as it flies, {@code from} (left, up, ahead of it: blocks) its middle, looking at that. */
    private static void alongside(String label, Vec3 from) {
        during(label, 30, () -> {
            follow(from);
            return null;
        }, () -> "");
    }

    private static void follow(Vec3 from) {
        GhidorahEntity g = client();
        if (g != null) {
            Vec3 middle = g.position().add(0.0, 14.0, 0.0).add(g.getDeltaMovement().scale(2.0));
            view(middle.add(g.local(from)), middle);
        }
    }

    // ------------------------------------------------------------------ its lightning
    private static void lightning() {
        act("wyvern: back where it struck, facing south", g -> face(g, AT));
        server("wyvern: a pig ahead of it", level -> {
            Pig pig = EntityType.PIG.create(level);
            pig.moveTo(AT.x, AT.y, AT.z + 75.0);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
        });
        camera("wyvern: its lightning", AT.add(95.0, 22.0, 45.0), AT.add(0.0, 20.0, 40.0), 80);
        waitTicks(30);
        server("wyvern: its lightning at the pig", level -> {
            GhidorahEntity g = onServer(level);
            List<Pig> pigs = level.getEntitiesOfClass(Pig.class, new AABB(AT, AT).inflate(120.0));
            if (g != null && !pigs.isEmpty()) {
                g.setTarget(pigs.get(0));
                g.startLightning();
            }
        });
        until("wyvern: firing (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.isFiring() && g.actionAge() >= GhidorahEntity.LIGHTNING_FIRE_TICK + 6;
        }, 80);
        shot("ghidorah_lightning");
        check("wyvern: its lightning cry heard (its own pack's)", () -> heard(0, "ghidorah.lightning_fire").isEmpty() ? "not heard" : null);
        check("wyvern: its lightning drawn from its mouth, where the server fires it from", () -> {
            GhidorahEntity g = client();
            if (g == null) {
                return "gone";
            }
            Vec3 drawn = g.drawnMouth;
            Vec3 fired = g.local(GhidorahEntity.MOUTH_STANDING);
            log(String.format("wyvern: mouth drawn %.1f up, %.1f out, %.1f along (the server's: %.1f up, %.1f, %.1f); beam to %s",
                    drawn.y, drawn.x, drawn.z, fired.y, fired.x, fired.z, g.getBeamEnd()));
            return drawn.distanceTo(fired) < 6.0 ? null : "drawn " + drawn.distanceTo(fired) + " blocks from where it fires";
        });
        checkServer("wyvern: the pig struck", level -> level.getEntitiesOfClass(Pig.class, new AABB(AT, AT).inflate(120.0), Pig::isAlive)
                .isEmpty() ? null : "the pig's still alive");
        checkServer("wyvern: its lightning recharging, 15 s at least", level -> {
            GhidorahEntity g = onServer(level);
            int wait = g == null ? -1 : g.getLightningCooldown();
            log("wyvern: its lightning recharged in " + wait + " ticks");
            return g != null && !g.lightningReady() && wait > GhidorahEntity.LIGHTNING_RECHARGE - 60 ? null : "recharged in " + wait;
        });
        // its stomp and its bite, one after the other (its wings as one animation blends into the next)
        until("wyvern: its lightning over (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.getAction() == GhidorahEntity.ACTION_NONE;
        }, 80);
        act("wyvern: a stomp", GhidorahEntity::startStomp);
        camera("wyvern: its stomp", AT.add(-80.0, 14.0, 40.0), AT.add(0.0, 18.0, 5.0), 75);
        WingChecks.hold("wyvern: its wing membranes on its wings, stomping", GhidorahEntity.class, 18);
        shot("ghidorah_stomp_wings");
        until("wyvern: its stomp over (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.getAction() == GhidorahEntity.ACTION_NONE;
        }, 80);
        act("wyvern: a bite, its jaws where the server bites", GhidorahEntity::startBite);
        double[] off = {Double.MAX_VALUE};
        until("wyvern: its jaws closing (on this client)", () -> {
            GhidorahEntity g = client();
            if (g == null || g.getAction() != GhidorahEntity.ACTION_BITE) {
                return false;
            }
            // (as it stood when it was last drawn: here that's some ticks ago, and it's turning all the while)
            if (g.drawnAge >= GhidorahEntity.BITE_TICK - 4 && g.drawnAge <= GhidorahEntity.BITE_TICK + 4) {
                for (float t = g.drawnAge - 1.0F; t <= g.drawnAge + 1.0F; t += 0.5F) {
                    off[0] = Math.min(off[0], g.drawnMouth.distanceTo(com.npjt25.godzillaminusone.entity.WyvernPose.jaws(Vec3.ZERO, g.drawnYaw, t / 20.0)));
                }
            }
            return g.actionAge() >= GhidorahEntity.BITE_TICK + 6;
        }, 80);
        shot("ghidorah_bite");
        check("wyvern: its jaws drawn where the server bites", () -> {
            log(String.format("wyvern: its mouth drawn %.2f blocks from where the server bites", off[0]));
            return off[0] < 4.0 ? null : off[0] + " blocks off";
        });
        until("wyvern: its bite over (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.getAction() == GhidorahEntity.ACTION_NONE;
        }, 80);
        act("wyvern: a bite", GhidorahEntity::startBite);
        WingChecks.hold("wyvern: its wing membranes on its wings, biting", GhidorahEntity.class, 30);
    }

    // ------------------------------------------------------------------ how it carries itself
    private static void moods() {
        server("wyvern: something off to its left", level -> {
            GhidorahEntity g = onServer(level);
            Pig pig = EntityType.PIG.create(level);
            pig.moveTo(AT.x + 45.0, AT.y, AT.z + 40.0);
            pig.setNoAi(true);
            level.addFreshEntity(pig);
            if (g != null) {
                face(g, AT);
                g.setTarget(pig);
            }
        });
        camera("wyvern: how it carries itself", AT.add(48.0, 16.0, 78.0), AT.add(0.0, 24.0, 6.0), 72);
        for (GhidorahEntity.Mood mood : new GhidorahEntity.Mood[] {GhidorahEntity.Mood.HUNTING, GhidorahEntity.Mood.INVESTIGATING, GhidorahEntity.Mood.STALKING}) {
            act("wyvern: " + mood, g -> g.showMood(mood));
            waitTicks(40);
            shot("ghidorah_" + mood.name().toLowerCase(java.util.Locale.ROOT));
        }
        check("wyvern: its head turned to it, its body not", () -> {
            GhidorahEntity g = client();
            float head = g == null ? 0.0F : net.minecraft.util.Mth.wrapDegrees(g.yHeadRot - g.getYRot());
            log("wyvern: its head turned " + head + " degrees");
            return head < -30.0F && head > -60.0F ? null : "its head turned " + head;
        });
        act("wyvern: riled", g -> {
            g.showMood(GhidorahEntity.Mood.AGITATED);
            g.startThreat();
        });
        waitTicks(12);
        shot("ghidorah_threat");
        waitTicks(30);
        server("wyvern: the pig gone", level -> level.getEntitiesOfClass(Pig.class, new AABB(AT, AT).inflate(120.0)).forEach(Entity::discard));
        act("wyvern: calm", g -> {
            g.setTarget(null);
            g.showMood(GhidorahEntity.Mood.CALM);
        });
    }

    // ------------------------------------------------------------------ its size
    private static void scale() {
        act("wyvern: standing still for its picture", g -> face(g, AT));
        server("wyvern: Godzilla Minus One beside it, and columns 45 and 50 blocks tall", level -> {
            GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
            godzilla.moveTo(AT.x + 40.0, AT.y, AT.z, 0.0F, 0.0F);
            godzilla.setYBodyRot(0.0F);
            godzilla.setYHeadRot(0.0F);
            godzilla.setNoAi(true);
            godzilla.skipIntro();       // (standing, not still rising out of the ground)
            level.addFreshEntity(godzilla);
            BlockPos ground = BlockPos.containing(AT.x - 35.0, AT.y, AT.z);
            for (int y = 0; y < 50; y++) {
                level.setBlock(ground.above(y), (y < 45 ? Blocks.GOLD_BLOCK : Blocks.RED_CONCRETE).defaultBlockState(), 2);
                level.setBlock(ground.above(y).east(), (y < 45 ? Blocks.GOLD_BLOCK : Blocks.RED_CONCRETE).defaultBlockState(), 2);
            }
        });
        camera("wyvern: beside Godzilla Minus One", AT.add(2.0, 24.0, 105.0), AT.add(2.0, 24.0, 0.0), 62);
        waitTicks(40);
        check("wyvern: its height", () -> {
            GhidorahEntity g = client();
            log(String.format("wyvern: drawn %.4fx: 93.18 units to the top of its head standing = %.2f blocks (Godzilla Minus One: 45.49);"
                    + " columns: gold 45 blocks, red to 50", GhidorahEntity.RENDER_SCALE, 93.18 * GhidorahEntity.UNIT));
            return g != null ? null : "gone";
        });
        shot("ghidorah_scale_beside_godzilla");
        server("wyvern: Godzilla gone again, and the columns", level -> {
            level.getEntitiesOfClass(GodzillaEntity.class, new AABB(AT, AT).inflate(150.0)).forEach(Entity::discard);
            BlockPos ground = BlockPos.containing(AT.x - 35.0, AT.y, AT.z);
            for (int y = 0; y < 50; y++) {
                level.setBlock(ground.above(y), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(ground.above(y).east(), Blocks.AIR.defaultBlockState(), 2);
            }
        });
        camera("wyvern: side", AT.add(-110.0, 26.0, 18.0), AT.add(0.0, 24.0, 15.0), 72);
        waitTicks(30);
        shot("ghidorah_side");
        camera("wyvern: front three-quarters, from the ground", AT.add(55.0, 3.0, 80.0), AT.add(0.0, 26.0, 0.0), 85);
        waitTicks(20);
        shot("ghidorah_ground_level");
    }

    // ------------------------------------------------------------------ half its health
    private static void broughtDown() {
        act("wyvern: up in the air", g -> {
            face(g, AT.add(0.0, 45.0, 0.0));
            g.startFlying();
        });
        camera("wyvern: brought down", AT.add(60.0, 20.0, 80.0), AT.add(0.0, 30.0, 0.0), 85);
        waitTicks(20);
        checkServer("wyvern: arrows hurt it, before", level -> {
            GhidorahEntity g = onServer(level);
            Arrow arrow = EntityType.ARROW.create(level);
            boolean hurt = g != null && g.hurt(level.damageSources().arrow(arrow, null), 5.0F);
            boolean spearable = g != null && g.atOrBelowHalf();
            log("wyvern: before: an arrow hurts it " + hurt + "; the spear could finish it: " + spearable);
            return hurt && !spearable ? null : "arrow hurt " + hurt + ", spearable " + spearable;
        });
        server("wyvern: a blow past half its health", level -> {
            GhidorahEntity g = onServer(level);
            if (g != null) {
                g.invulnerableTime = 0;
                g.hurt(level.damageSources().generic(), g.getMaxHealth());
            }
        });
        checkServer("wyvern: stopped at half, forced down, shots shrugged off", level -> {
            GhidorahEntity g = onServer(level);
            if (g == null) {
                return "gone";
            }
            Arrow arrow = EntityType.ARROW.create(level);
            boolean hurt = g.hurt(level.damageSources().arrow(arrow, null), 5.0F);
            log(String.format("wyvern: health %.1f of %.1f, %s, immune to shots %b, an arrow hurts it %b", g.getHealth(), g.getMaxHealth(),
                    g.phase(), g.isImmuneToShots(), hurt));
            return g.getHealth() == g.getMaxHealth() * 0.5F && g.phase() == GhidorahEntity.Phase.DESCENT && g.isImmuneToShots() && !hurt
                    ? null : "health " + g.getHealth() + ", " + g.phase();
        });
        waitTicks(12);
        shot("ghidorah_forced_down");
        until("wyvern: pinned to the ground, struggling (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.getPhase() == GhidorahEntity.Phase.STRUGGLE;
        }, 200);
        waitTicks(25);
        shot("ghidorah_struggle");
        checkServer("wyvern: struggling from when it hit the ground", level -> {
            GhidorahEntity g = onServer(level);
            log("wyvern: struggling, " + (g == null ? -1 : g.struggleLeft()) + " ticks left");
            return g != null && g.struggleLeft() > GhidorahEntity.STRUGGLE_TICKS - 60 ? null : "left " + (g == null ? -1 : g.struggleLeft());
        });
        // the rest of its 40 seconds down, each stage of it
        int[] left = {600, 390, 250, 90, 25};
        String[] stage = {"wings", "snap", "gather", "rise", "spread"};
        for (int i = 0; i < left.length; i++) {
            int ticks = left[i];
            act("wyvern: struggling, " + stage[i], g -> g.setStruggleLeft(ticks));
            waitTicks(18);
            shot("ghidorah_struggle_" + stage[i]);
        }
        act("wyvern: struggling again", g -> g.setStruggleLeft(700));
        waitTicks(20);
    }

    // ------------------------------------------------------------------ the spear, its ritual, King Ghidorah
    /** The thrown spear, if there's one about. */
    @Nullable
    private static LightningRodSpearEntity spear(ServerLevel level) {
        List<LightningRodSpearEntity> all = level.getEntitiesOfClass(LightningRodSpearEntity.class, new AABB(AT, AT).inflate(200.0));
        return all.isEmpty() ? null : all.get(0);
    }

    /** Where the player stands to throw the spear: on the ground ahead of it and off to one side. */
    private static Vec3 throwingSpot(@Nullable GhidorahEntity g) {
        Vec3 at = g == null ? AT.add(-16.0, 0.0, 36.0) : g.position().add(g.local(new Vec3(-16.0, 0.0, 36.0)));
        return new Vec3(at.x, AT.y, at.z);
    }

    /** The player (on this client) turns to look at {@code target}, seen through their own eyes. */
    private static void aimAt(String label, java.util.function.Supplier<Vec3> target) {
        once(label, () -> {
            Minecraft mc = Minecraft.getInstance();
            Vec3 to = target.get();
            if (mc.player != null && to != null) {
                float[] aim = ShotsHarness.look(mc.player.getEyePosition(), to);
                mc.player.setYRot(aim[0]);
                mc.player.setXRot(aim[1]);
            }
            view(null, null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
        });
    }

    /** The player draws the spear back (the use key held) and lets go: thrown, as a player throws it. */
    private static void throwSpear(String label) {
        once(label + ": drawn back", () -> Minecraft.getInstance().options.keyUse.setDown(true));
        waitTicks(15);
        once(label + ": let go", () -> Minecraft.getInstance().options.keyUse.setDown(false));
    }

    private static void execution() {
        checkServer("wyvern: brought down, at exactly half its health: the spear can finish it", level -> {
            GhidorahEntity g = onServer(level);
            log("wyvern: brought down: health " + (g == null ? -1 : g.getHealth()) + " of " + (g == null ? -1 : g.getMaxHealth()));
            return g != null && g.getHealth() == g.getMaxHealth() * 0.5F && g.atOrBelowHalf() ? null : "not at exactly half, or can't be speared";
        });
        // the player on foot off to its side, the Lightning Rod Spear in hand
        server("wyvern: the player on foot, the spear in hand", level -> {
            Vec3 at = throwingSpot(onServer(level));
            net.minecraft.server.level.ServerPlayer player = serverPlayer(level);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.teleportTo(level, at.x, at.y, at.z, 0.0F, 0.0F);
            player.getInventory().clearContent();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get()));
        });
        waitTicks(5);
        // thrown at nothing at all: the open ground ahead, away from it
        aimAt("wyvern: the player aims at the open ground", () -> {
            Minecraft mc = Minecraft.getInstance();
            GhidorahEntity g = client();
            if (mc.player == null) {
                return null;
            }
            Vec3 away = g == null ? new Vec3(0.0, 0.0, 1.0) : mc.player.position().subtract(g.position()).multiply(1.0, 0.0, 1.0).normalize();
            return mc.player.position().add(away.scale(12.0));
        });
        waitTicks(3);
        throwSpear("wyvern: the spear thrown at the ground");
        untilServer("wyvern: lightning strikes the spear where it lands", level -> {
            LightningRodSpearEntity spear = spear(level);
            return spear != null && spear.lightningAt() != null;
        }, 60);
        shot("spear_lightning_strike");
        checkServer("wyvern: out of the player's hand (nothing refused), lightning down on it where it landed", level -> {
            net.minecraft.server.level.ServerPlayer player = serverPlayer(level);
            LightningRodSpearEntity spear = spear(level);
            log("wyvern: the spear thrown at the ground: in hand now " + player.getMainHandItem() + "; lightning at "
                    + (spear == null ? null : spear.lightningAt()) + ", the player at " + player.position());
            return player.getMainHandItem().isEmpty() && spear != null && spear.lightningAt() != null
                    && spear.lightningAt().distanceTo(player.position()) > 5.0 ? null : "not thrown, or no lightning";
        });
        untilServer("wyvern: the spear lying on the ground", level -> {
            LightningRodSpearEntity spear = spear(level);
            return spear != null && spear.isLanded();
        }, 60);
        waitTicks(10);
        shot("spear_lying_there");
        server("wyvern: the player walks over to it (the fire the lightning lit put out)", level -> {
            LightningRodSpearEntity spear = spear(level);
            if (spear == null) {
                return;
            }
            for (BlockPos p : BlockPos.betweenClosed(spear.blockPosition().offset(-3, -1, -3), spear.blockPosition().offset(3, 3, 3))) {
                if (level.getBlockState(p).is(net.minecraft.tags.BlockTags.FIRE)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            net.minecraft.server.level.ServerPlayer player = serverPlayer(level);
            player.clearFire();
            player.teleportTo(level, spear.getX(), AT.y, spear.getZ(), player.getYRot(), 0.0F);
        });
        untilServer("wyvern: picked up again: the spear back in the player's inventory", level -> spear(level) == null
                && serverPlayer(level).getInventory().contains(new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get())), 40);
        // and at Ghidorah, brought down
        server("wyvern: back to the throwing spot, the spear in hand", level -> {
            Vec3 at = throwingSpot(onServer(level));
            net.minecraft.server.level.ServerPlayer player = serverPlayer(level);
            player.teleportTo(level, at.x, at.y, at.z, 0.0F, 0.0F);
            player.getInventory().clearContent();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get()));
        });
        waitTicks(5);
        aimAt("wyvern: the player aims at it", () -> {
            GhidorahEntity g = client();
            return g == null ? null : g.position().add(0.0, 14.0, 0.0);
        });
        waitTicks(3);
        throwSpear("wyvern: the spear thrown at it");
        waitTicks(4);
        shot("ghidorah_spear_in_flight");
        until("wyvern: executed (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.getPhase() == GhidorahEntity.Phase.DEAD;
        }, 100);
        waitTicks(45);
        shot("ghidorah_collapsed");
        checkServer("wyvern: its ritual's strikes", level -> {
            GhidorahEntity g = onServer(level);
            if (g == null) {
                return "gone";
            }
            int[] t = g.ritualStrikes();
            log("wyvern: its ritual: " + t.length + " strikes at " + java.util.Arrays.toString(t) + " ticks; " + g.strikesDone() + " so far, "
                    + g.ritualTicks() + " ticks in");
            return t.length >= 5 && t.length <= 10 && t[t.length - 1] == GhidorahEntity.TRANSFORMATION_TICKS ? null : "strikes " + java.util.Arrays.toString(t);
        });
        camera("wyvern: its ritual", AT.add(70.0, 30.0, 80.0), AT.add(0.0, 4.0, 5.0), 80);
        act("wyvern: on to its next strike (not its last)", g -> {
            int[] t = g.ritualStrikes();
            if (g.strikesDone() < t.length - 1) {
                g.setRitualTicks(Math.max(g.ritualTicks(), t[g.strikesDone()] - 3));
            }
        });
        // (its flash is drawn for 12 ticks from the strike, by this client's clock against the server's time of the strike:
        // a few ticks apart when the server runs behind the client, so any age from 0 to 8 is this strike's, the last
        // strike's flash being 19 ticks or more old by now)
        until("wyvern: struck, the flash over its wings and neck (on this client)", () -> {
            GhidorahEntity g = client();
            return g != null && g.isDeadOrDying() && g.flashAge() >= 0 && g.flashAge() <= 8;
        }, 60);
        shot("ghidorah_ritual_strike");
        transformation();
        act("wyvern: on to its last strike", g -> g.setRitualTicks(Math.max(g.ritualTicks(), GhidorahEntity.TRANSFORMATION_TICKS - 4)));
        until("wyvern: King Ghidorah risen (on this client)", () -> client() == null && ShotsHarness.find(KingGhidorahEntity.class) != null, 80);
        checkServer("wyvern: exactly one King Ghidorah, where its corpse lay", level -> {
            List<KingGhidorahEntity> kings = level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(AT, AT).inflate(60.0));
            log("wyvern: risen: " + kings.size() + " King Ghidorah");
            kings.forEach(k -> k.setNoAi(true));
            return kings.size() == 1 ? null : kings.size() + " King Ghidorahs";
        });
        camera("wyvern: King Ghidorah risen", AT.add(60.0, 20.0, 90.0), AT.add(0.0, 40.0, 0.0), 85);
        waitTicks(30);
        shot("ghidorah_resurrected_king_ghidorah");
    }
}
