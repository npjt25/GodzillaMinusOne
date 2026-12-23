package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.EmilyChaseEffects;
import com.npjt25.godzillaminusone.client.ShindenControls;
import com.npjt25.godzillaminusone.client.render.ChaseWater;
import com.npjt25.godzillaminusone.client.render.EmilyUnbuilt;
import com.npjt25.godzillaminusone.entity.EmilyChaseController;
import com.npjt25.godzillaminusone.entity.EmilyChaseState;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity.ChaseView;
import com.npjt25.godzillaminusone.item.EmilyItem;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.*;

/**
 * Godzilla Minus Zero after an Emily (entity.EmilyChaseController), for real, on a sea 60 blocks deep: twice with W held
 * down all the way, looked at from alongside, from ahead and from her pilot's seat, and on after her once she's up, she on
 * cruise control; and once with W let go for a while.
 */
final class ChaseScenes {
    private static final double SURFACE = -1.0 + 8.0 / 9.0;

    /** How many times slower than real he goes after her here (ShotsHarness.slow): there's no graphics card to draw it with. */
    private static final int PACE = 5;

    private ChaseScenes() {
    }

    private static EmilyEntity plane() {
        return find(EmilyEntity.class);
    }

    private static GodzillaMinusZeroEntity zero() {
        return find(GodzillaMinusZeroEntity.class);
    }

    private static ChaseView chase() {
        GodzillaMinusZeroEntity zero = zero();
        return zero == null ? null : zero.chaseView(1.0F);
    }

    /** What's been seen of him, tick by tick, on this client. */
    private static final class Seen {
        Vec3 last;
        double worst;
        String when = "";
        int unseen;
        int ticks;
        int quads;
        int thrown;
        int stalls;
        int steady;
        private long looked;
        private int catchingUp;
        EmilyChaseState was = EmilyChaseState.NORMAL;
        final List<String> phases = new ArrayList<>();

        void look() {
            // (this machine stopped for a moment, building or drawing: a while to catch up with the server after)
            long at = System.nanoTime();
            if (this.looked != 0L && at - this.looked > 200_000_000L + 100_000_000L * PACE) {
                this.stalls++;
                this.catchingUp = 25;
            }
            this.looked = at;
            this.catchingUp--;
            ChaseView view = chase();
            if (view == null || view.state().hidden()) {
                this.last = null;
                return;
            }
            this.ticks++;
            if (view.state() != this.was) {
                this.was = view.state();
                this.phases.add(this.was + "@" + this.ticks);
            }
            this.quads = Math.max(this.quads, ChaseWater.quads());
            this.thrown = Math.max(this.thrown, EmilyChaseEffects.thrown());
            if (this.last != null && this.catchingUp <= 0) {
                this.steady++;
                double moved = view.origin().subtract(this.last).horizontalDistance();
                double off = Math.abs(moved - view.speed());
                if (off > this.worst) {
                    this.worst = off;
                    this.when = view.state() + ", " + (int) view.in() + " ticks in: moved " + String.format("%.2f", moved) + ", swimming at " + String.format("%.2f", view.speed());
                }
            }
            this.last = view.origin();
            if (!zero().drawn) {
                this.unseen++;
            }
        }
    }

    private static Seen seen = new Seen();

    /** The camera by him ({@code eye}, {@code target}: to his right, up from the water, ahead of his chest), going along with him, till {@code there}. */
    private static void beside(String name, Vec3 eye, Vec3 target, BooleanSupplier there) {
        until("chase: " + name, () -> {
            seen.look();
            ChaseView view = chase();
            if (view == null) {
                return false;
            }
            Vec3 fore = Vec3.directionFromRotation(0.0F, view.yaw());
            Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
            Vec3 chest = view.at("chest");
            Vec3 from = new Vec3(chest.x, view.surface(), chest.z);
            view(from.add(right.scale(eye.x)).add(0.0, eye.y, 0.0).add(fore.scale(eye.z)),
                    from.add(right.scale(target.x)).add(0.0, target.y, 0.0).add(fore.scale(target.z)));
            return there.getAsBoolean();
        }, 900);
    }

    /** The camera by her (as {@link #beside}: from where she is), till {@code there}. */
    private static void besideHer(String name, Vec3 eye, Vec3 target, BooleanSupplier there) {
        until("chase: " + name, () -> {
            seen.look();
            EmilyEntity plane = plane();
            if (plane == null) {
                return there.getAsBoolean();
            }
            Vec3 fore = Vec3.directionFromRotation(0.0F, plane.getYRot());
            Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
            Vec3 from = new Vec3(plane.getX(), SURFACE, plane.getZ());
            view(from.add(right.scale(eye.x)).add(0.0, eye.y, 0.0).add(fore.scale(eye.z)),
                    from.add(right.scale(target.x)).add(0.0, target.y, 0.0).add(fore.scale(target.z)));
            return there.getAsBoolean();
        }, 900);
    }

    private static BooleanSupplier at(EmilyChaseState state, int in) {
        return () -> {
            ChaseView view = chase();
            return view != null && (view.state() == state && view.in() >= in || view.state().ordinal() > state.ordinal());
        };
    }

    private static void picture(String name) {
        shot("chase_" + name);
        once("chase: " + name + ", what's drawn", () -> {
            ChaseView view = chase();
            EmilyEntity plane = plane();
            log(String.format("chase: %s: %s, %s ticks in, his snout %s blocks behind her tail; %d water surfaces, %d particles a tick", name, view == null ? null : view.state(),
                    view == null ? null : (int) view.in(), view == null || plane == null ? null : String.format("%.1f", gap(view, plane)), ChaseWater.quads(), EmilyChaseEffects.thrown()));
        });
    }

    private static double gap(ChaseView view, EmilyEntity plane) {
        Vec3 fore = Vec3.directionFromRotation(0.0F, view.yaw());
        Vec3 off = plane.getTailPosition().subtract(view.at("snout"));
        return off.x * fore.x + off.z * fore.z;
    }

    private static void game() {
        once("chase: the game's own camera", () -> {
            view(null, null);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
    }

    private static void clear(ServerLevel level) {
        List<Entity> old = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (e instanceof EmilyEntity || e instanceof GodzillaMinusZeroEntity) {
                old.add(e);
            }
        });
        serverPlayer(level).stopRiding();
        old.forEach(Entity::discard);
    }

    /** An Emily on the water at x = {@code x}, the player at her controls, and him lying in wait for her. */
    private static void stage(String name, int x) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 at = new Vec3(x + 0.5, SURFACE, 0.5);
        once("chase: " + name + ": W up", () -> {
            mc.options.keyUp.setDown(false);
            view(null, null);
            seen = new Seen();
        });
        server("chase: " + name + ": there", level -> {
            clear(level);
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level, at.x, at.y + 12.0, at.z - 60.0, 0.0F, 20.0F);
        });
        waitTicks(160);
        server("chase: " + name + ": her, and him", level -> {
            if (EmilyItem.place(level, at, 0.0F, null) == null) {
                throw new IllegalStateException("no room for her");
            }
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            zero.moveTo(at.x + 40.0, at.y - 50.0, at.z - 150.0, 0.0F, 0.0F);
            zero.setYBodyRot(0.0F);
            zero.setYHeadRot(0.0F);
            level.addFreshEntity(zero);
            zero.skipIntro();
            zero.setBreathCooldown(20 * 600);
        });
        until("chase: " + name + ": both there, on this client", () -> plane() != null && zero() != null, 200);
        server("chase: " + name + ": aboard", level -> {
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            List<EmilyEntity> planes = new ArrayList<>();
            level.getAllEntities().forEach(e -> {
                if (e instanceof EmilyEntity plane) {
                    planes.add(plane);
                }
            });
            player.startRiding(planes.get(0), true);
        });
        // (as far behind her as he is, this client's told nothing of him till he's nearer: fourteen chunks of land's as far as it sees)
        untilServer("chase: " + name + ": he's lying in wait", level -> EmilyChaseController.last(level) != null
                && EmilyChaseController.last(level).state() == EmilyChaseState.AMBUSH_WAITING && serverPlayer(level).getVehicle() == EmilyChaseController.last(level).plane(), 900);
        waitTicks(40);
    }

    static void script() {
        Minecraft mc = Minecraft.getInstance();
        commands("gamerule doMobSpawning false", "time set 6000", "weather clear");
        once("chase: seeing 14 chunks", () -> {
            mc.options.renderDistance().set(14);
            mc.options.simulationDistance().set(14);
            mc.options.fov().set(70);
        });

        // ------------------------------------------------------------ once from alongside
        stage("alongside", 0);
        int[] since = {0};
        double[] gap = {0.0};
        Vec3[] there = {Vec3.ZERO};
        checkServer("chase: he's lying behind her on the sea floor", level -> {
            EmilyChaseController chase = EmilyChaseController.last(level);
            there[0] = chase.zero().position();
            log(String.format("chase: %s, his snout %.1f blocks behind her tail, he himself %.1f under the water", chase.state(), chase.gap(), SURFACE - chase.zero().getY()));
            return chase.state() == EmilyChaseState.AMBUSH_WAITING && Math.abs(chase.gap() - 12.0) < 2.5 ? null : chase.state() + ", " + chase.gap() + " blocks";
        });
        once("chase: a look at where he is", () -> {
            view(new Vec3(there[0].x - 56.0, SURFACE + 26.0, there[0].z + 70.0), new Vec3(there[0].x, SURFACE, there[0].z + 40.0));
        });
        waitTicks(40);
        check("chase: nothing of him is drawn, lying in wait", () -> (zero() == null || !zero().drawn) && EmilyChaseEffects.thrown() == 0 ? null
                : "drawn, or " + EmilyChaseEffects.thrown() + " particles");
        shot("chase_01_lying_in_wait_unseen");
        game();
        waitTicks(10);
        shot("chase_02_parked");
        slow(PACE);
        check("chase: he's made no sound", () -> heard(since[0], "emily_chase_rumble").isEmpty() ? null : "heard");
        once("chase: W down", () -> {
            since[0] = now();
            mc.options.keyUp.setDown(true);
        });
        beside("the approach, under the water", new Vec3(-46.0, 26.0, 40.0), new Vec3(0.0, -8.0, 4.0), at(EmilyChaseState.UNDERWATER_APPROACH, 45));
        picture("03_underwater_approach");
        beside("his fins coming up", new Vec3(-46.0, 9.0, 14.0), new Vec3(0.0, 4.0, -8.0), at(EmilyChaseState.DORSAL_REVEAL, 24));
        picture("04_dorsal_reveal");
        beside("breaching", new Vec3(-62.0, 15.0, 48.0), new Vec3(0.0, 17.0, 2.0), at(EmilyChaseState.SURFACE_BREACH, 14));
        picture("05_breach");
        beside("throwing himself forward", new Vec3(-66.0, 13.0, 34.0), new Vec3(0.0, 12.0, 10.0), at(EmilyChaseState.FORWARD_DIVE, 8));
        picture("06_forward_dive");
        beside("gathering speed", new Vec3(-52.0, 14.0, 34.0), new Vec3(0.0, 0.0, 0.0), at(EmilyChaseState.SWIM_ACCELERATION, 26));
        picture("07_swim_acceleration");
        beside("flat out, from alongside", new Vec3(-58.0, 13.0, 16.0), new Vec3(0.0, 0.0, 6.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 40));
        picture("08_high_speed_pursuit");
        beside("flat out, from ahead", new Vec3(-20.0, 11.0, 66.0), new Vec3(0.0, 1.0, 0.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 100));
        picture("09_high_speed_from_ahead");
        besideHer("closing on her", new Vec3(-52.0, 14.0, 22.0), new Vec3(0.0, 3.0, -22.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 200));
        picture("10_closing");
        besideHer("coming off the water", new Vec3(-50.0, 9.0, 4.0), new Vec3(0.0, 4.0, -22.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 285));
        picture("11_takeoff");
        besideHer("his head coming up", new Vec3(-50.0, 11.0, -14.0), new Vec3(0.0, 8.0, -22.0), at(EmilyChaseState.BITE_PREPARATION, 12));
        picture("12_bite_preparation");
        besideHer("lunging", new Vec3(-48.0, 14.0, -14.0), new Vec3(0.0, 13.0, -22.0), at(EmilyChaseState.UPWARD_LUNGE, 11));
        picture("13_lunge");
        besideHer("falling back", new Vec3(-62.0, 16.0, -20.0), new Vec3(0.0, 10.0, -26.0), at(EmilyChaseState.MISSED_BITE_RECOVERY, 14));
        picture("14_falls_back");
        // (she's away: her cruise control on, at the highest it goes, and he goes on after her)
        once("chase: W up, she's away", () -> mc.options.keyUp.setDown(false));
        server("chase: cruise control", level -> EmilyChaseController.last(level).plane().nextCruise(serverPlayer(level)));
        besideHer("on after her", new Vec3(-74.0, 30.0, 0.0), new Vec3(0.0, 9.0, -30.0), at(EmilyChaseState.AFTER_HER, 90));
        picture("15_after_her_in_the_air");
        besideHer("on after her, from ahead", new Vec3(-16.0, 8.0, 62.0), new Vec3(0.0, 17.0, -10.0), at(EmilyChaseState.AFTER_HER, 170));
        picture("16_after_her_from_ahead");
        checkServer("chase: he's after her in the air as fast as she goes at 67%", level -> {
            EmilyChaseController chase = EmilyChaseController.last(level);
            EmilyEntity plane = chase.plane();
            log(String.format("chase: after her in the air: he %.2f blocks/s, she %.2f at %d%%, %.1f blocks behind her tail, she %.1f up", chase.speed(), plane.getCurrentSpeed(), plane.getCruise(),
                    chase.gap(), plane.getY() - SURFACE));
            return chase.state() == EmilyChaseState.AFTER_HER && Math.abs(chase.speed() - 32.16) < 0.05 && plane.getCruise() == 67 ? null : chase.state() + " at " + chase.speed() + ", she at " + plane.getCruise();
        });
        game();
        waitTicks(12);
        shot("chase_17_away_on_cruise_control");
        check("chase: she's away, whole", () -> plane() != null && plane().isAirborne() ? null : "she's " + plane());
        server("chase: he's called off", level -> EmilyChaseController.last(level).stop());
        until("chase: he's himself", () -> zero() == null || !zero().inChase(), 100);
        slow(1);
        checkServer("chase: ...by 1 to 3 blocks", level -> {
            EmilyChaseController chase = EmilyChaseController.last(level);
            log("chase: the first:\n" + chase.report(20));
            gap[0] = chase.clearance();
            return chase.caughtAt() < 0 && chase.clearance() >= 1.0 && chase.clearance() <= 3.0 ? null : chase.result();
        });
        report("his swimming");
        check("chase: heard as it happened", () -> {
            StringBuilder missing = new StringBuilder();
            for (String sound : new String[] {"rumble", "surface", "breach", "cascade", "chest", "swim", "lunge", "snap", "recovery"}) {
                if (heard(since[0], "emily_chase_" + sound).isEmpty()) {
                    missing.append(' ').append(sound);
                }
            }
            return missing.isEmpty() ? null : "not heard:" + missing;
        });

        // ------------------------------------------------------------ again, from her, and closer to
        stage("from her", 2000);
        slow(PACE);
        once("chase: W down again", () -> mc.options.keyUp.setDown(true));
        once("chase: Free Look, round behind", () -> ShindenControls.FREE_LOOK.setDown(true));
        waitTicks(3);
        once("chase: looking behind", () -> {
            mc.player.setYRot(plane().getYRot() + 180.0F);
            mc.player.setXRot(4.0F);
        });
        until("chase: his fins, from her", () -> {
            seen.look();
            return at(EmilyChaseState.DORSAL_REVEAL, 34).getAsBoolean();
        }, 300);
        picture("20_fins_from_her");
        until("chase: his breach, from her", () -> {
            seen.look();
            return at(EmilyChaseState.SURFACE_BREACH, 26).getAsBoolean();
        }, 300);
        picture("21_breach_from_her");
        until("chase: his chest on the water, from her", () -> {
            seen.look();
            return at(EmilyChaseState.FORWARD_DIVE, 24).getAsBoolean();
        }, 300);
        picture("22_chest_first_from_her");
        until("chase: after her, from her", () -> {
            seen.look();
            return at(EmilyChaseState.HIGH_SPEED_PURSUIT, 120).getAsBoolean();
        }, 500);
        picture("23_pursuit_from_her");
        once("chase: Free Look up, for a moment", () -> ShindenControls.FREE_LOOK.setDown(false));
        until("chase: her pilot's own view", () -> {
            seen.look();
            return at(EmilyChaseState.HIGH_SPEED_PURSUIT, 145).getAsBoolean();
        }, 300);
        picture("33_pilots_own_view");
        check("chase: the pilot's camera is between her and him", () -> {
            ChaseView view = chase();
            Vec3 fore = Vec3.directionFromRotation(0.0F, view.yaw());
            double back = plane().position().subtract(mc.gameRenderer.getMainCamera().getPosition()).dot(fore);
            double him = plane().position().subtract(view.at("fin_1")).dot(fore);
            log(String.format("chase: the pilot's camera is %.1f blocks behind her, his highest fin %.1f", back, him));
            return back > 14.0 && back < him - 2.0 ? null : back + " blocks behind her, his highest fin " + him;
        });
        once("chase: from in front of her (F5)", () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        until("chase: in front of her", () -> {
            seen.look();
            return at(EmilyChaseState.HIGH_SPEED_PURSUIT, 158).getAsBoolean();
        }, 300);
        picture("34_from_in_front_f5");
        once("chase: Free Look again", () -> ShindenControls.FREE_LOOK.setDown(true));
        beside("close to, his head and shoulders", new Vec3(-27.0, 6.0, 40.0), new Vec3(0.0, 1.0, 12.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 182));
        picture("24_swimming_close");
        beside("from over him", new Vec3(-24.0, 44.0, -52.0), new Vec3(0.0, 0.0, 0.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 230));
        picture("25_from_above");
        once("chase: the game's camera, looking behind", () -> {
            view(null, null);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setYRot(plane().getYRot() + 180.0F);
            mc.player.setXRot(12.0F);
        });
        until("chase: his head coming up, from her", () -> {
            seen.look();
            return at(EmilyChaseState.BITE_PREPARATION, 14).getAsBoolean();
        }, 500);
        picture("26_bite_preparation_from_her");
        // (as the film ends: from the water ahead, she going over, his fins and then his jaws behind her)
        besideHer("under her, from ahead", new Vec3(-9.0, 3.5, 40.0), new Vec3(3.0, 15.0, -14.0), at(EmilyChaseState.UPWARD_LUNGE, 7));
        picture("27_lunge_from_ahead");
        besideHer("his jaws", new Vec3(-26.0, 17.0, -12.0), new Vec3(0.0, 15.0, -18.0), at(EmilyChaseState.UPWARD_LUNGE, 13));
        picture("28_jaws");
        besideHer("he falls back, from ahead", new Vec3(-9.0, 3.5, 20.0), new Vec3(2.0, 12.0, -30.0), at(EmilyChaseState.MISSED_BITE_RECOVERY, 12));
        picture("29_falls_back_from_ahead");
        until("chase: on after her again", () -> {
            seen.look();
            return at(EmilyChaseState.AFTER_HER, 6).getAsBoolean();
        }, 300);
        server("chase: he's called off again", level -> EmilyChaseController.last(level).stop());
        until("chase: he's himself again", () -> zero() == null || !zero().inChase(), 100);
        slow(1);
        once("chase: Free Look up", () -> ShindenControls.FREE_LOOK.setDown(false));
        report("his swimming, again");

        // ------------------------------------------------------------ and W let go
        stage("caught", 4000);
        slow(PACE);
        once("chase: W down, the third time", () -> mc.options.keyUp.setDown(true));
        besideHer("swimming at her", new Vec3(-56.0, 16.0, 10.0), new Vec3(0.0, 2.0, -40.0), at(EmilyChaseState.HIGH_SPEED_PURSUIT, 30));
        once("chase: W up", () -> mc.options.keyUp.setDown(false));
        besideHer("he has her", new Vec3(-46.0, 13.0, -8.0), new Vec3(0.0, 7.0, -12.0), () -> plane() == null || zero() != null && zero().chaseState() == EmilyChaseState.SUCCESSFUL_BITE);
        picture("30_caught");
        beside("she breaks up", new Vec3(-54.0, 14.0, 34.0), new Vec3(0.0, 4.0, 14.0), () -> plane() == null);
        picture("31_broken_up");
        until("chase: he's gone under with her", () -> zero() == null || !zero().inChase(), 300);
        slow(1);
        checkServer("chase: caught, once, and her pilot's alive", level -> {
            EmilyChaseController chase = EmilyChaseController.last(level);
            log("chase: the third:\n" + chase.report(20));
            ServerPlayer player = serverPlayer(level);
            return chase.caughtAt() > 0 && chase.plane().isRemoved() && player.isAlive() && player.getVehicle() == null ? null : chase.result() + ", " + player.getVehicle();
        });
        game();
        waitTicks(10);
        shot("chase_32_after");
        once("chase: done", () -> {
            view(null, null);
            log("chase: drawn in " + EmilyUnbuilt.filled() + " frames the game left them out of");
        });
        server("chase: cleared", ChaseScenes::clear);
    }

    private static void report(String what) {
        check("chase: " + what + ", smooth on this client", () -> {
            log(String.format("chase: %s: furthest from his speed in a tick %.2f blocks (%s); not drawn in %d of %d ticks (%d of them steady, %d stalls of this machine's); at most %d water surfaces, %d particles a tick; %s", what,
                    seen.worst, seen.when, seen.unseen, seen.ticks, seen.steady, seen.stalls, seen.quads, seen.thrown, seen.phases));
            if (seen.steady < 100 && seen.worst <= 2.0 && ModList.get().isLoaded("oculus")) {
                log("chase: " + what + ": NOT JUDGED, this machine drew too few steady ticks with shaders on (" + seen.steady + ")");
                return null;        // (judged without them, in the chase job)
            }
            return seen.worst > 2.0 ? "a jump: " + seen.when : seen.ticks < 400 || seen.steady < 100 ? "seen for only " + seen.ticks + " ticks, " + seen.steady + " steady" : seen.quads == 0 || seen.thrown == 0 ? "no water drawn" : null;
        });
    }
}
