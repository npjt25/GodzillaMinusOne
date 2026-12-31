package com.npjt25.godzillaminusone.gametest;

import com.mojang.authlib.GameProfile;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.OdoChecks;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.OdoMove;
import com.npjt25.godzillaminusone.entity.OdoPose;
import com.npjt25.godzillaminusone.entity.SearchlightEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Odo Island Monster's hunting (entity.OdoAttacks, OdoMind, OdoSenses, OdoMoveControl): what his jaws and his foot
 * hurt and when, his bites played out whole in a frenzy, whom he throws, how he gets up to speed, what he sees and hears,
 * and whom he loses.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class OdoGameTests {
    private static final String FLOOR = "test_floor";

    /** A pig that can take it, where he has it (right, ahead of him), standing still. */
    private static Pig pig(GameTestHelper helper, OdoIslandMonsterEntity odo, double right, double up, double ahead) {
        Pig pig = EntityType.PIG.create(helper.getLevel());
        Vec3 at = odo.locator(right, up, ahead);
        pig.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        pig.setHealth(1000.0F);
        pig.setNoAi(true);
        helper.getLevel().addFreshEntity(pig);
        return pig;
    }

    private static Player player(GameTestHelper helper, Vec3 at) {
        Player player = new Player(helper.getLevel(), BlockPos.containing(at), 0.0F, new GameProfile(UUID.randomUUID(), "odo-prey")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);        // (facing away from him)
        return player;
    }

    private static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    /** Whoever his jaws shut on is bitten, once, as they shut; not whoever's behind him, well out in front, or under his chin. */
    @GameTest(template = FLOOR, batch = "gmo_odo_jaws", timeoutTicks = 60)
    public static void hisBiteHurtsWhoHisJawsShutOn(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -7, -8, 15, 24, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        odo.setNoAi(true);
        Pig meant = pig(helper, odo, 1.0, 0.0, 7.0);
        Pig behind = pig(helper, odo, 0.0, 0.0, -5.0);
        Pig beyond = pig(helper, odo, 0.0, 0.0, 14.0);
        Pig under = pig(helper, odo, -2.5, 0.0, 2.0);
        OdoChecks.begin(odo, OdoMove.BITE, meant);
        long began = helper.getTick();
        long[] hit = {-1};
        float[] took = {0.0F};
        helper.onEachTick(() -> {
            if (hit[0] < 0 && lost(meant) > 0.0F) {
                hit[0] = helper.getTick() - began;
                took[0] = lost(meant);
            }
        });
        helper.runAtTickTime(began + 30, () -> {
            helper.assertTrue(hit[0] >= 13 && hit[0] <= 17, "bitten as his jaws shut (15 ticks in), not at " + hit[0]);
            helper.assertTrue(lost(meant) == took[0], "once: " + took[0] + ", then " + lost(meant));
            helper.assertTrue(lost(behind) == 0.0F && lost(beyond) == 0.0F && lost(under) == 0.0F,
                    "nobody else: behind him " + lost(behind) + ", beyond " + lost(beyond) + ", under his chin " + lost(under));
            helper.assertTrue(odo.getMove() == OdoMove.NONE, "and he's done with it");
            ModGameTests.remove(odo, meant, behind, beyond, under);
            release.run();
            helper.succeed();
        });
    }

    /** A wall he can't break between them: he bites the wall, not them. */
    @GameTest(template = FLOOR, batch = "gmo_odo_jaws_wall", timeoutTicks = 60)
    public static void hisBiteDoesntGoThroughAWall(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -7, -8, 15, 24, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        odo.setNoAi(true);
        for (int x = -7; x <= 15; x++) {
            for (int y = 1; y <= 16; y++) {
                helper.setBlock(new BlockPos(x, floor + y, 10), Blocks.OBSIDIAN.defaultBlockState());
            }
        }
        Pig meant = pig(helper, odo, 0.0, 0.0, 7.3);
        OdoChecks.begin(odo, OdoMove.BITE, meant);
        helper.runAtTickTime(helper.getTick() + 30, () -> {
            helper.assertTrue(lost(meant) == 0.0F, "behind a wall, he shouldn't be bitten: " + lost(meant));
            ModGameTests.remove(odo, meant);
            release.run();
            helper.succeed();
        });
    }

    /** His stomp: all of it right under his foot, half further out, only a push past that, nothing further, or up on a roof. */
    @GameTest(template = FLOOR, batch = "gmo_odo_foot", timeoutTicks = 60)
    public static void hisStompHurtsWhoHisFootComesDownOn(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -14, -10, 22, 24, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        odo.setNoAi(true);
        Vec3 foot = OdoPose.STOMPING_FOOT;
        helper.assertTrue(foot.x > 1.0 && foot.z > 1.0, "his right foot, ahead of him: " + foot);
        Pig right = pig(helper, odo, foot.x, 0.0, foot.z + 1.0);
        Pig near = pig(helper, odo, foot.x + 3.8, 0.0, foot.z);
        Pig far = pig(helper, odo, foot.x, 0.0, foot.z + 5.7);
        Pig out = pig(helper, odo, foot.x + 9.0, 0.0, foot.z);
        Vec3 up = odo.locator(foot.x - 3.6, 0.0, foot.z + 1.5);
        helper.getLevel().setBlockAndUpdate(BlockPos.containing(up).above(3), Blocks.OBSIDIAN.defaultBlockState());
        Pig roof = pig(helper, odo, foot.x - 3.6, 4.0, foot.z + 1.5);
        OdoChecks.begin(odo, OdoMove.STOMP, right);
        long began = helper.getTick();
        long[] hit = {-1};
        boolean[] pushed = new boolean[2];
        helper.onEachTick(() -> {
            if (hit[0] < 0 && lost(right) > 0.0F) {
                hit[0] = helper.getTick() - began;
                pushed[0] = far.getDeltaMovement().horizontalDistance() > 0.3;
                pushed[1] = out.getDeltaMovement().horizontalDistance() > 0.05;
            }
        });
        helper.runAtTickTime(began + 45, () -> {
            helper.assertTrue(hit[0] >= 20 && hit[0] <= 24, "as his foot lands (22 ticks in), not at " + hit[0]);
            helper.assertTrue(lost(right) > 15.0F && Math.abs(lost(near) - lost(right) * 0.5F) < 1.0F, "under it " + lost(right) + ", further out " + lost(near));
            helper.assertTrue(lost(far) == 0.0F && pushed[0], "past that only pushed: " + lost(far) + ", " + pushed[0]);
            helper.assertTrue(lost(out) == 0.0F && !pushed[1] && lost(roof) == 0.0F, "nothing 9 off (" + lost(out) + ") or up on a roof (" + lost(roof) + ")");
            ModGameTests.remove(odo, right, near, far, out, roof);
            release.run();
            helper.succeed();
        });
    }

    /** In a frenzy, one bite after another, none's cut short by the next, and each that lands hurts once. */
    @GameTest(template = FLOOR, batch = "gmo_odo_frenzied", timeoutTicks = 420)
    public static void inAFrenzyHeFinishesEachMove(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -9, -8, 17, 30, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        Pig prey = pig(helper, odo, 0.0, 0.0, 9.0);
        OdoChecks.frenzy(odo, prey);
        // (thrown, a pig without a mind of its own hangs in the air where he can't get at it)
        boolean grabs = Config.ODO_GRAB.get();
        Config.ODO_GRAB.set(false);
        MobGriefing.whenOver(helper, () -> Config.ODO_GRAB.set(grabs));
        int[] moves = {0, 0};
        OdoMove[] at = {OdoMove.NONE};
        int[] start = {0};
        helper.onEachTick(() -> {
            OdoChecks.frenzy(odo, prey);
            OdoMove now = odo.getMove();
            if (now != at[0] || now != OdoMove.NONE && OdoChecks.began(odo) != start[0]) {
                if (at[0] != OdoMove.NONE && at[0] != OdoMove.GRAB) {
                    double took = (helper.getLevel().getGameTime() - start[0]) * (at[0] == OdoMove.STOMP ? 1.75 : 1.5) / 20.0;
                    helper.assertTrue(took >= at[0].length - 0.15, at[0] + " cut off after " + took + " of its " + at[0].length + " seconds");
                    moves[0]++;
                }
                at[0] = now;
                start[0] = OdoChecks.began(odo);
            }
        });
        helper.runAtTickTime(400, () -> {
            helper.assertTrue(moves[0] >= 8, "at it again and again, not " + moves[0] + " times in 20 seconds: " + OdoChecks.standing(odo, prey));
            float each = (float) odo.getAttributeValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(lost(prey) > each && lost(prey) <= each * (moves[0] + 1.5F), moves[0] + " moves, " + lost(prey) + " damage");
            ModGameTests.remove(odo, prey);
            release.run();
            helper.succeed();
        });
    }

    /** He snatches someone up, holds them in his jaws, and throws them a fair way; he hurts them once, and lets go. */
    @GameTest(template = FLOOR, batch = "gmo_odo_grab", timeoutTicks = 200)
    public static void heGrabsAndThrows(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -14, -8, 22, 34, 18);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        odo.setNoAi(true);
        Pig prey = pig(helper, odo, 0.0, 0.0, 6.8);
        prey.setNoAi(false);        // (one without doesn't fly when it's thrown)
        prey.goalSelector.removeAllGoals(g -> true);
        OdoChecks.begin(odo, OdoMove.GRAB, prey);
        long began = helper.getTick();
        int[] held = {0};
        double[] high = {0.0};
        long[] gone = {-1};
        Vec3[] from = {Vec3.ZERO};
        helper.onEachTick(() -> {
            if (prey.getVehicle() == odo) {
                held[0]++;
                high[0] = Math.max(high[0], prey.getY() - odo.getY());
                from[0] = prey.position();
            } else if (held[0] > 0 && gone[0] < 0) {
                gone[0] = helper.getTick() - began;
            }
        });
        helper.runAtTickTime(began + 120, () -> {
            helper.assertTrue(held[0] >= 25 && held[0] <= 42, "held for a second and a half or so, not " + held[0] + " ticks");
            helper.assertTrue(high[0] > 3.0, "lifted off the ground: " + high[0]);
            helper.assertTrue(gone[0] >= 48 && gone[0] <= 56, "let go 51 ticks in, not " + gone[0]);
            double far = prey.position().subtract(from[0]).horizontalDistance();
            helper.assertTrue(far > 5.0 && far < 14.0, "thrown 9 blocks or so, not " + far);
            helper.assertTrue(lost(prey) > 0.0F && lost(prey) < 20.0F, "hurt a little: " + lost(prey));
            helper.assertTrue(!odo.isVehicle(), "nobody in his jaws");
            // ...and gone himself with someone in them, they're free
            prey.moveTo(odo.locator(0.0, 0.0, 6.8));
            OdoChecks.begin(odo, OdoMove.GRAB, prey);
        });
        helper.runAtTickTime(began + 150, () -> {
            helper.assertTrue(prey.getVehicle() == odo, "had again");
            odo.nuke();
            helper.assertTrue(prey.getVehicle() == null && prey.isAlive(), "burnt, he lets go");
            ModGameTests.remove(odo, prey);
            release.run();
            helper.succeed();
        });
    }

    /** Someone who's not in front of him when he commits, or steps well aside after, isn't bitten: a player can dodge. */
    @GameTest(template = FLOOR, batch = "gmo_odo_dodge", timeoutTicks = 60)
    public static void aPlayerCanGetOutOfHisWay(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -9, -8, 17, 24, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        odo.setNoAi(true);
        Player prey = player(helper, odo.locator(0.0, 0.0, 7.0));
        helper.getLevel().addFreshEntity(prey);
        OdoChecks.begin(odo, OdoMove.BITE, prey);
        helper.runAtTickTime(helper.getTick() + 9, () -> prey.moveTo(odo.locator(5.5, 0.0, 7.0)));
        helper.runAtTickTime(helper.getTick() + 28, () -> {
            helper.assertTrue(prey.getHealth() == prey.getMaxHealth(), "out of the way, not bitten: " + prey.getHealth());
            ModGameTests.remove(odo, prey);
            release.run();
            helper.succeed();
        });
    }

    /** From standing he takes most of a second to get to a run, never turns all at once, and pulls up over a few blocks. */
    @GameTest(template = FLOOR, batch = "gmo_odo_momentum", timeoutTicks = 200)
    public static void heGetsUpToSpeedAndStopsInHisOwnTime(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -9, -8, 17, 60, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 2);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 54.5));
        odo.spottedBy(light, null);
        double[] last = {0.0};
        double[] most = {0.0, 0.0, 0.0};
        float[] yaw = {odo.getYRot()};
        helper.onEachTick(() -> {
            double pace = odo.pace();
            most[0] = Math.max(most[0], pace);
            most[1] = Math.max(most[1], Math.abs(pace - last[0]));
            most[2] = Math.max(most[2], Math.abs(Mth.wrapDegrees(odo.getYRot() - yaw[0])));
            last[0] = pace;
            yaw[0] = odo.getYRot();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(light.isRemoved(), "he should get there and smash it: " + odo.debugState());
            helper.assertTrue(most[0] > 0.45, "at a run: " + most[0]);
            helper.assertTrue(most[1] < 0.06, "faster or slower by no more than a tenth of that a tick: " + most[1]);
            helper.assertTrue(most[2] < 8.5F, "nor round by more than 8 degrees: " + most[2]);
            ModGameTests.remove(odo);
            release.run();
        });
    }

    /** What he makes of someone: less crouched, off to one side, behind something; and once they're gone from sight he loses them. */
    @GameTest(template = FLOOR, batch = "gmo_odo_sight", timeoutTicks = 400)
    public static void heLosesSomeoneWhoHides(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -9, -8, 17, 40, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 0);
        odo.setNoAi(true);
        Player prey = player(helper, odo.locator(0.0, 0.0, 20.0));
        prey.setGlowingTag(true);       // (as good as lit: the room's as dark as may be)
        double standing = OdoChecks.noticeable(odo, prey);
        prey.setPose(Pose.CROUCHING);
        prey.setShiftKeyDown(true);
        double crouched = OdoChecks.noticeable(odo, prey);
        prey.setShiftKeyDown(false);
        prey.setPose(Pose.STANDING);
        helper.assertTrue(standing > 25.0 && crouched < standing * 0.7, "noticed from " + standing + " standing, " + crouched + " crouched");
        Player back = player(helper, odo.locator(0.0, 0.0, -10.0));
        helper.assertTrue(OdoChecks.noticeable(odo, back) == 0.0, "nor behind him");
        helper.assertTrue(OdoChecks.visible(odo, prey) == 1.0, "nothing in the way");
        OdoChecks.frenzy(odo, prey);
        Vec3 was = prey.position();
        helper.runAtTickTime(helper.getTick() + 10, () -> {
            // a wall across the room, and off along behind it
            for (int x = -9; x <= 17; x++) {
                for (int y = 1; y <= 16; y++) {
                    helper.setBlock(new BlockPos(x, floor + y, 14), Blocks.OBSIDIAN.defaultBlockState());
                }
            }
            Vec3 now = was.add(8.0, 0.0, 12.0);
            prey.moveTo(now.x, now.y, now.z);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 60, "given a while");
            helper.assertTrue(OdoChecks.visible(odo, prey) == 0.0, "behind the wall");
            helper.assertTrue(odo.getTarget() == null && odo.isSearching(), "lost sight of them, he should search: " + odo.debugState());
            helper.assertTrue(odo.searchingAt().distanceTo(was) < 9.0 && odo.searchingAt().distanceTo(prey.position()) > 6.0,
                    "where he last saw them (" + was + "), not where they are (" + prey.position() + "): " + odo.searchingAt());
            ModGameTests.remove(odo);
            release.run();
        });
    }

    /** A noise and he stops and turns to it; another, and he goes to look; a wall between muffles it; he knows only roughly where. */
    @GameTest(template = FLOOR, batch = "gmo_odo_hearing", timeoutTicks = 300)
    public static void heGoesToSeeWhatHeHears(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -9, -8, 17, 40, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 0);
        Vec3 noise = odo.locator(3.0, 0.0, 22.0);
        double far = odo.position().distanceTo(noise);
        OdoChecks.hear(odo, noise, far - 2.0);
        helper.assertTrue(OdoChecks.mood(odo).equals("CALM"), "too far off to hear");
        OdoChecks.hear(odo, noise, 25.0);
        helper.assertTrue(OdoChecks.mood(odo).equals("SUSPICIOUS"), "he should stop and stare, not be " + OdoChecks.mood(odo));
        helper.runAtTickTime(helper.getTick() + 18, () -> OdoChecks.hear(odo, noise, 25.0));
        boolean[] looked = {false};
        double[] nearest = {far};
        helper.onEachTick(() -> {
            looked[0] |= OdoChecks.mood(odo).equals("INVESTIGATING");
            nearest[0] = Math.min(nearest[0], odo.position().distanceTo(noise));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(looked[0], "heard again, he should go and look: " + odo.debugState());
            helper.assertTrue(nearest[0] < 14.0, "over to it: " + nearest[0] + " off, " + odo.debugState());
            helper.assertTrue(odo.getTarget() == null && !odo.isFrenzied(), "after nobody");
            ModGameTests.remove(odo);
            release.run();
        });
    }

    /** A searchlight behind him finds him: round to it in under half a second, roaring, and at a run at it within two and a half. */
    @GameTest(template = FLOOR, batch = "gmo_odo_jumpscare", timeoutTicks = 80)
    public static void aSearchlightHasHimRoundAndAtIt(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -7, -4, 15, 54, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 50.5));
        Vec3 to = light.position().subtract(odo.position());
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        odo.setYRot(yaw + 170.0F);
        Vec3 from = odo.position();
        odo.spottedBy(light, null);
        helper.assertTrue(odo.isStartled(), "roaring at once: " + odo.debugState());
        helper.runAfterDelay(9, () -> helper.assertTrue(Math.abs(Mth.wrapDegrees(odo.getYRot() - yaw)) < 12.0F,
                "facing it, was " + Mth.wrapDegrees(odo.getYRot() - yaw) + " degrees off"));
        helper.runAfterDelay(26, () -> helper.assertTrue(odo.position().distanceTo(from) < 2.0, "standing there to roar: " + odo.position().distanceTo(from)));
        helper.runAfterDelay(60, () -> {
            double gone = from.distanceTo(light.position()) - odo.position().distanceTo(light.position());
            helper.assertTrue(!odo.isStartled() && gone > 6.0, "well on his way to it: " + gone + ", " + odo.debugState());
            light.discard();
            ModGameTests.remove(odo);
            release.run();
            helper.succeed();
        });
    }

    /** With his jumpscare at a searchlight off (enableOdoSearchlightReaction), he roars at it at once, as he did. */
    @GameTest(template = FLOOR, batch = "gmo_odo_no_start", timeoutTicks = 40)
    public static void withoutHisStartHeRoarsAtOnce(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -7, -4, 15, 24, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 20.5));
        Config.ODO_LIGHT_REACTION.set(false);
        odo.spottedBy(light, null);
        Config.ODO_LIGHT_REACTION.set(true);
        helper.assertTrue(odo.isStridingRoar() && !odo.isStartled(), "striding and roaring at it: " + odo.debugState());
        // (another searchlight on him, no nearer: he keeps to the first)
        SearchlightEntity other = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(8.5, floor + 1, 20.5));
        odo.spottedBy(other, null);
        helper.assertTrue(odo.getHuntedLight() == light, "one at a time");
        for (Entity e : new Entity[] {light, other}) {
            e.discard();
        }
        ModGameTests.remove(odo);
        release.run();
        helper.succeed();
    }

    /** Whoever worked the light gone from it, and it switched off, as he rounds on it: he's seen where it is, and smashes it. */
    @GameTest(template = FLOOR, batch = "gmo_odo_light_out", timeoutTicks = 400)
    public static void theLightGoingOutDoesntSaveIt(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -7, -4, 15, 34, 16);
        OdoIslandMonsterEntity odo = ModGameTests.spawnOdo(helper, floor, 4);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 26.5));
        Pig operator = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 30.5));
        operator.setNoAi(true);
        odo.spottedBy(light, operator);
        helper.runAtTickTime(helper.getTick() + 15, () -> {
            helper.assertTrue(odo.isStartled(), "rounding on it");
            light.setSwitchedOn(false);
            operator.discard();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(light.isRemoved(), "smashed all the same: " + odo.debugState());
            helper.assertTrue(odo.isLookingAbout() && !odo.isSearching() && odo.getTarget() == null, "then after nobody: " + odo.debugState());
            ModGameTests.remove(odo);
            release.run();
        });
    }

    /** Six of them at once, all in a frenzy after something with a house round it: what they take of a tick (50 ms of it). */
    @GameTest(template = FLOOR, batch = "gmo_odo_crowd", timeoutTicks = 300)
    public static void aCrowdOfThemDoesntHoldUpTheGame(GameTestHelper helper) {
        int floor = ModGameTests.floorY(helper);
        Runnable release = ModGameTests.room(helper, floor, -30, -8, 38, 50, 16);
        List<Entity> all = new ArrayList<>();
        ModGameTests.spawnOdo(helper, floor, 4).discard();
        List<OdoIslandMonsterEntity> odos = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            OdoIslandMonsterEntity odo = helper.spawn(ModEntities.ODO_ISLAND_MONSTER.get(), new Vec3(-23.5 + 11 * i, floor + 1, 0.5));
            BlockPos house = new BlockPos(-24 + 11 * i, floor + 1, 30);
            for (BlockPos p : BlockPos.betweenClosed(house.offset(-3, 0, -3), house.offset(3, 7, 3))) {
                if (Math.abs(p.getX() - house.getX()) == 3 || Math.abs(p.getZ() - house.getZ()) == 3 || p.getY() == house.getY() + 7) {
                    helper.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
            Pig prey = pig(helper, odo, 0.0, 0.0, 30.0);
            OdoChecks.frenzy(odo, prey);
            odos.add(odo);
            all.add(odo);
            all.add(prey);
        }
        // (a second tick of theirs each tick, timed: the world gives them the other)
        long[] took = {0L, 0L, 0L};
        helper.onEachTick(() -> {
            if (took[1] >= 200) {
                return;
            }
            long from = System.nanoTime();
            for (OdoIslandMonsterEntity odo : odos) {
                odo.tick();
            }
            long ns = System.nanoTime() - from;
            took[0] += ns;
            took[1]++;
            took[2] = Math.max(took[2], ns);
        });
        helper.runAtTickTime(220, () -> {
            double each = took[0] / 1.0E6 / took[1] / odos.size();
            GodzillaMinusOne.LOGGER.info(String.format("odo crowd: %.3f ms a tick each of six, the most for all six at once %.1f ms", each, took[2] / 1.0E6));
            int hurt = 0;
            for (Entity e : all) {
                hurt += e instanceof Pig pig && lost(pig) > 0.0F ? 1 : 0;
            }
            helper.assertTrue(hurt >= 5, "each through the house and at its prey, not " + hurt);
            helper.assertTrue(each < 2.0, each + " ms a tick each");
            ModGameTests.remove(all.toArray(new Entity[0]));
            release.run();
            helper.succeed();
        });
    }
}
