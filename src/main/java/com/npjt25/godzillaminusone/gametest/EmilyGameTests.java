package com.npjt25.godzillaminusone.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import com.npjt25.godzillaminusone.entity.EmilyPart;
import com.npjt25.godzillaminusone.entity.EmilyTrack;
import com.npjt25.godzillaminusone.item.EmilyItem;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * The Emily (entity.EmilyEntity, entity.EmilyFlight): her model exactly as supplied; off the water on tick 240 at 24
 * blocks a second, never by the clock alone; flat out at 22 seconds; put down on water and nowhere else; her crew and who
 * flies her; coming down on the water; running into things; saved and loaded.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class EmilyGameTests {
    private static final String FLOOR = "test_floor";
    private static final int DEPTH = 3;

    private static void near(GameTestHelper helper, String what, double is, double wanted, double within) {
        if (Math.abs(is - wanted) > within) {
            helper.fail(String.format("%s: %.4f, not %.4f (within %.4f)", what, is, wanted, within));
        }
    }

    private static void need(GameTestHelper helper, boolean ok, String otherwise) {
        if (!ok) {
            helper.fail(otherwise);
        }
    }

    // ------------------------------------------------------------------ her model

    @GameTest(template = FLOOR, batch = "gmo_emily")
    public static void herModelIsTheSuppliedOneByteForByte(GameTestHelper helper) {
        String[][] files = {{"geo/entity/emily.geo.json", "9f1a42cab0f2a9773d8ac89db571affd3d7518347ebc68cba2ac8c95a2a4dde8"},
                {"textures/entity/emily.png", "c80872fe2a1694c184ceb415e3b876e2809380202ae3d55828007388bed618e8"},
                {"animations/entity/emily.animation.json", "ac9adb92efe3ca812716c674dc09f9ec46dabc4f6318abf60506e89ce7eea514"}};
        try {
            for (String[] file : files) {
                byte[] bytes = read(file[0]);
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                need(helper, hash.equals(file[1]), file[0] + " isn't the supplied file: " + hash);
            }
            JsonObject geometry = JsonParser.parseString(new String(read(files[0][0]), StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            int bones = 0;
            int cubes = 0;
            for (JsonElement bone : geometry.getAsJsonArray("bones")) {
                bones++;
                cubes += bone.getAsJsonObject().has("cubes") ? bone.getAsJsonObject().getAsJsonArray("cubes").size() : 0;
            }
            need(helper, bones == 36 && cubes == 1640, bones + " bones and " + cubes + " cubes, not 36 and 1640");
        } catch (IOException | GeneralSecurityException e) {
            helper.fail("couldn't read her model: " + e);
        }
        helper.succeed();
    }

    private static byte[] read(String file) throws IOException {
        try (InputStream in = EmilyGameTests.class.getResourceAsStream("/assets/godzillaminusone/" + file)) {
            if (in == null) {
                throw new IOException(file + " is missing");
            }
            return in.readAllBytes();
        }
    }

    // ------------------------------------------------------------------ how she flies, on paper

    private static final class OnPaper {
        final EmilyFlight flight = new EmilyFlight();
        double y;
        double x;
        int ticks;

        void run(int n, boolean power, boolean brake, double nose) {
            for (int i = 0; i < n; i++) {
                this.flight.step(power, brake, 0.0, nose, this.y, Math.max(0.0, this.y), true);
                this.y += this.flight.vy;
                this.x += this.flight.speed / 20.0;
                this.ticks++;
            }
        }
    }

    @GameTest(template = FLOOR, batch = "gmo_emily")
    public static void offTheWaterAtTwelveSecondsAndFlatOutAtTwentyTwo(GameTestHelper helper) {
        OnPaper plane = new OnPaper();
        plane.run(1, true, false, 0.0);
        near(helper, "speed after 1 tick", plane.flight.speed, 0.1, 1.0E-9);
        double[][] rpm = {{20, 240}, {40, 436.7}, {80, 513.3}, {120, 590}, {160, 666.7}, {200, 743.3}};
        for (double[] at : rpm) {
            plane.run((int) at[0] - plane.ticks, true, false, 0.0);
            near(helper, "rpm at tick " + (int) at[0], plane.flight.rpm, at[1], 5.0);
        }
        plane.run(39, true, false, 0.0);
        need(helper, !plane.flight.flying, "off the water before tick 240");
        near(helper, "speed at tick 239", plane.flight.speed, 23.9, 1.0E-6);
        plane.run(1, true, false, 0.0);
        need(helper, plane.flight.flying, "not off the water at tick 240");
        near(helper, "speed at tick 240", plane.flight.speed, 24.0, 1.0E-6);
        near(helper, "rpm at tick 240", plane.flight.rpm, 820.0, 1.0);
        near(helper, "how far she ran", plane.x, 144.6, 0.5);
        plane.run(199, true, false, 0.0);
        need(helper, plane.flight.speed < 48.0 - 1.0E-6, "flat out before 22 s");
        plane.run(1, true, false, 0.0);
        near(helper, "speed at 22 s", plane.flight.speed, 48.0, 1.0E-6);
        near(helper, "rpm at 22 s", plane.flight.rpm, 980.0, 1.0);
        double up = plane.y;
        plane.run(200, true, false, 0.0);
        near(helper, "height, held level for 10 s", plane.y, up, 0.05);
        plane.run(400, false, false, 0.0);
        near(helper, "speed with W let go", plane.flight.speed, 32.0, 1.0E-6);
        // too slow: her nose drops and she sinks, and power brings her back
        plane.y = 200.0;
        plane.run(140, false, true, 0.0);
        need(helper, plane.flight.speed < 20.0 && plane.flight.state() == EmilyFlight.State.STALL && plane.flight.vy < -0.1 && plane.flight.pitch < 0.0,
                "slow, she didn't stall: " + plane.flight.speed + " blocks a second, climbing " + plane.flight.vy);
        plane.run(300, true, false, 5.0);
        need(helper, plane.flight.state() == EmilyFlight.State.AIRBORNE && plane.flight.vy > 0.0, "power didn't bring her out of it");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_emily")
    public static void lettingGoOfThePowerPutsOffHerTakeoff(GameTestHelper helper) {
        OnPaper plane = new OnPaper();
        plane.run(120, true, false, 0.0);
        plane.run(40, false, false, 0.0);
        double left = plane.flight.speed;
        need(helper, left > 6.0 && left < 12.0, "letting go of W for 2 s should lose some of her speed, not all: " + left);
        plane.run(120, true, false, 0.0);
        need(helper, !plane.flight.flying, "she took off by the clock, not by her speed");
        plane.run((int) Math.ceil((24.0 - plane.flight.speed) / 0.1 - 1.0E-6), true, false, 0.0);
        need(helper, plane.flight.flying, "not off at 24 blocks a second: " + plane.flight.speed);
        // S slows her harder than letting go
        OnPaper braked = new OnPaper();
        braked.run(120, true, false, 0.0);
        braked.run(40, false, true, 0.0);
        need(helper, braked.flight.speed < left - 1.0, "S doesn't slow her more than letting go of W");
        // another takeoff time or speed still takes just that long; figures that contradict each other are put right
        EmilyFlight.Settings other = EmilyFlight.Settings.checked(8.0, 30.0, 10.0, 20.0, 40.0, 2.4, 24.0, 18.0, 820.0, 500.0, 900.0, 240.0, 140.0);
        need(helper, other.minimumSpeed() < other.takeoffSpeed() && other.takeoffSpeed() < other.maximumSpeed() && other.cruiseSpeed() >= other.minimumSpeed()
                && other.idleRpm() <= other.takeoffRpm() && other.takeoffRpm() <= other.maximumRpm(), "contradictions left in: " + other);
        OnPaper changed = new OnPaper();
        changed.flight.settings = other;
        changed.run(159, true, false, 0.0);
        need(helper, !changed.flight.flying, "8 s takeoff: off too soon");
        changed.run(1, true, false, 0.0);
        need(helper, changed.flight.flying, "8 s takeoff: not off at tick 160");
        helper.succeed();
    }

    /** Each setting of her cruise control holds its share of full throttle, level, from above it and from below; W and S come first. */
    @GameTest(template = FLOOR, batch = "gmo_emily")
    public static void cruiseControlHoldsWhatItsSetTo(GameTestHelper helper) {
        int percent = 0;
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            percent = EmilyFlight.nextCruise(percent);
            all.append(percent).append(' ');
        }
        need(helper, all.toString().equals("67 55 45 35 ") && EmilyFlight.nextCruise(percent) == 0, "its settings: " + all + "then " + EmilyFlight.nextCruise(percent));
        for (int setting : EmilyFlight.CRUISES) {
            double wanted = 48.0 * setting / 100.0;
            for (double from : new double[] {48.0, 24.0}) {
                OnPaper plane = new OnPaper();
                plane.y = 100.0;
                plane.flight.flying = true;
                plane.flight.speed = from;
                plane.flight.rpm = 820.0;
                plane.flight.cruise = setting / 100.0;
                plane.run(700, false, false, 0.0);
                String what = "at " + setting + "% from " + from + " blocks/s, ";
                near(helper, what + "speed", plane.flight.speed, wanted, 1.0E-6);
                near(helper, what + "throttle", plane.flight.throttle, setting / 100.0, 1.0E-6);
                double up = plane.y;
                need(helper, up > 97.0, what + "she lost height settling: " + (100.0 - up));
                plane.run(600, false, false, 0.0);
                near(helper, what + "height, 30 s on", plane.y, up, 0.05);
                near(helper, what + "lift", plane.flight.lift(), 1.0, 1.0E-9);
                need(helper, plane.flight.state() == EmilyFlight.State.AIRBORNE, what + "she's " + plane.flight.state());
                // she still climbs on it; W opens her right up, and let go she comes back to it; S takes it off
                plane.run(100, false, false, 12.0);
                need(helper, plane.y > up + 5.0 && Math.abs(plane.flight.speed - wanted) < 1.0E-6, what + "no climbing: " + (plane.y - up));
                plane.run(500, true, false, 0.0);
                near(helper, what + "with W held", plane.flight.speed, 48.0, 1.0E-6);
                plane.run(700, false, false, 0.0);
                near(helper, what + "W let go", plane.flight.speed, wanted, 1.0E-6);
                plane.run(1, false, true, 0.0);
                need(helper, plane.flight.cruise == 0.0, what + "S didn't take it off");
            }
        }
        // set on the water it does nothing till she's up, and coming down takes it off
        OnPaper wet = new OnPaper();
        wet.flight.cruise = 0.67;
        wet.run(100, false, false, 0.0);
        near(helper, "speed on the water, nobody's hand on the throttle", wet.flight.speed, 0.0, 1.0E-9);
        wet.run(260, true, false, 0.0);
        wet.run(300, false, false, 0.0);
        near(helper, "speed once she's up", wet.flight.speed, 48.0 * 0.67, 1.0E-6);
        for (int i = 0; i < 2000 && wet.flight.flying; i++) {
            wet.run(1, false, false, -8.0);
        }
        need(helper, !wet.flight.flying && wet.flight.cruise == 0.0, "still set, down on the water");
        helper.succeed();
    }

    // ------------------------------------------------------------------ in the world

    private static EmilyEntity plane(GameTestHelper helper, double x, double y, double z, float yaw) {
        EmilyEntity plane = ModEntities.EMILY.get().create(helper.getLevel());
        BlockPos base = ShinseiMaruGameTests.base(helper);
        plane.moveTo(base.getX() + 0.5 + x, y, base.getZ() + 0.5 + z, yaw, 0.0F);
        helper.getLevel().addFreshEntity(plane);
        return plane;
    }

    /** Water {@code z0} to {@code z1}, 37 wide, the way clear over it, everything along it ticking. */
    private static Runnable lane(GameTestHelper helper, int z0, int z1, int above) {
        Runnable undo = ShinseiMaruGameTests.water(helper, -18, z0, 18, z1, DEPTH);
        ShinseiMaruGameTests.clearOver(helper, -18, z0, 18, z1, DEPTH, above);
        List<BlockPos> spots = new ArrayList<>();
        for (int z = z0; z <= z1; z += 16) {
            spots.add(ShinseiMaruGameTests.base(helper).offset(0, 0, z));
        }
        ChunkWaits.notTicking(helper.getLevel(), spots);
        return undo;
    }

    private static double rest(GameTestHelper helper) {
        return ShinseiMaruGameTests.surface(helper, DEPTH) - EmilyEntity.DRAFT;
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_takeoff", timeoutTicks = 900)
    public static void sheTakesOffFromTheWater(GameTestHelper helper) {
        Runnable undo = lane(helper, -20, 262, 14);
        double rest = rest(helper);
        EmilyEntity plane = plane(helper, 0.0, rest, 0.0, 0.0F);
        Vec3 from = plane.position();
        int[] began = {-1};
        double[] lastY = {rest};
        double[] ran = {0.0};
        helper.onEachTick(() -> {
            if (plane.isRemoved() || plane.tickCount < 5) {
                return;
            }
            if (began[0] < 0) {
                near(helper, "she drifted before anyone flew her", plane.position().distanceTo(from), 0.0, 0.2);
                plane.autopilot(true, false, 0.0, 0.0);
                began[0] = plane.tickCount;
                return;
            }
            int t = plane.tickCount - began[0];
            need(helper, Math.abs(plane.getY() - lastY[0]) < 0.4, "she jumped " + (plane.getY() - lastY[0]) + " blocks up or down in a tick, at " + t);
            lastY[0] = plane.getY();
            if (t == 1) {
                need(helper, plane.getZ() > from.z, "she didn't move at once");
            } else if (t == 120) {
                near(helper, "speed at 6 s", plane.getCurrentSpeed(), 12.0, 0.01);
                near(helper, "how near to taking off", plane.getTakeoffProgress(), 0.5, 0.01);
                need(helper, plane.isTakingOff() && plane.isOnWater() && plane.isEngineRunning(), "not running up on the water at 6 s");
            } else if (t == 239) {
                need(helper, !plane.isAirborne(), "off before tick 240");
            } else if (t == 240) {
                need(helper, plane.isAirborne() && !plane.isOnWater(), "not off at tick 240: " + plane.getCurrentSpeed() + " blocks a second");
                near(helper, "speed at tick 240", plane.getCurrentSpeed(), 24.0, 0.001);
                ran[0] = plane.getZ() - from.z;
                near(helper, "how far she ran", ran[0], 144.6, 1.0);
                near(helper, "off her line", plane.getX(), from.x, 0.01);
            } else if (t == 290) {
                need(helper, plane.getY() > rest + 6.0, "50 ticks after taking off only " + (plane.getY() - rest) + " up");
                need(helper, plane.getHealth() == com.npjt25.godzillaminusone.Config.EMILY_HEALTH.get().floatValue(), "hurt by taking off");
                GodzillaMinusOne.LOGGER.info("[emily] off at tick 240 after {} blocks; {} up at tick 290", ran[0], plane.getY() - rest);
                plane.discard();
                undo.run();
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_landing", timeoutTicks = 1200)
    public static void sheComesDownOnTheWaterAndFloats(GameTestHelper helper) {
        Runnable undo = lane(helper, -20, 200, 14);
        double rest = rest(helper);
        EmilyEntity plane = plane(helper, 0.0, rest + 4.0, 0.0, 0.0F);
        plane.flight().flying = true;
        plane.flight().speed = 26.0;
        plane.flight().rpm = 820.0;
        plane.autopilot(false, false, 0.0, -4.0);
        int[] down = {-1};
        double[] last = {26.0};
        helper.onEachTick(() -> {
            if (plane.isRemoved()) {
                return;
            }
            double speed = plane.getCurrentSpeed();
            need(helper, last[0] - speed < 1.0, "she lost " + (last[0] - speed) + " blocks a second in a tick");
            last[0] = speed;
            need(helper, plane.getY() > rest - 1.2, "she sank: " + (plane.getY() - rest));
            if (down[0] < 0 && plane.isOnWater()) {
                down[0] = plane.tickCount;
                need(helper, speed > 15.0, "she stopped dead on the water: " + speed);
                need(helper, plane.flight().flap > 5.0, "her flaps weren't down");
            }
            if (down[0] >= 0 && plane.tickCount == down[0] + 420) {
                near(helper, "speed at rest", speed, 0.0, 0.01);
                near(helper, "how she floats", plane.getY(), rest, 0.12);
                need(helper, plane.getFlightState() == EmilyFlight.State.ENGINE_OFF && !plane.isEngineRunning(), "engines still on: " + plane.getFlightState());
                need(helper, plane.getHealth() == com.npjt25.godzillaminusone.Config.EMILY_HEALTH.get().floatValue(), "hurt by landing");
                plane.discard();
                undo.run();
                helper.succeed();
            }
        });
        helper.runAtTickTime(1190, () -> helper.fail("still at " + plane.position() + ", " + plane.getFlightState() + ", down at " + down[0]));
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_crew", timeoutTicks = 900)
    public static void onlyHerPilotFliesHerAndFourFit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Runnable undo = lane(helper, -20, 60, 12);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        double surface = ShinseiMaruGameTests.surface(helper, DEPTH);
        // put down on the water, facing the way asked, at her waterline; not where there's no room, nor on land
        EmilyEntity plane = EmilyItem.place(level, new Vec3(base.getX() + 0.5, surface, base.getZ() + 0.5), 0.0F, null);
        need(helper, plane != null, "couldn't put her down on open water");
        near(helper, "her waterline", plane.getY(), surface - EmilyEntity.DRAFT, 0.01);
        near(helper, "her heading", plane.getYRot(), 0.0, 0.01);
        need(helper, EmilyItem.place(level, new Vec3(base.getX() + 0.5, surface, base.getZ() + 55.5), 0.0F, null) == null, "put down with her bow in the wall at the end");
        need(helper, EmilyItem.place(level, new Vec3(base.getX() + 80.5, surface, base.getZ() + 0.5), 0.0F, null) == null, "put down where there's no water");
        Vec3 at = plane.position();

        List<Player> crew = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Player player = helper.makeMockPlayer();
            player.setPos(at.x, at.y + 2.0, at.z);
            crew.add(player);
        }
        EmilyPart part = plane.getParts()[2];
        crew.get(0).zza = 1.0F;             // (W, held as he got off something else)
        for (int i = 0; i < 4; i++) {
            part.interact(crew.get(i), InteractionHand.MAIN_HAND);
            need(helper, crew.get(i).getVehicle() == plane, "number " + (i + 1) + " couldn't climb aboard");
        }
        part.interact(crew.get(4), InteractionHand.MAIN_HAND);
        need(helper, crew.get(4).getVehicle() == null, "a fifth got aboard");
        need(helper, plane.getPilot() == crew.get(0), "the first aboard isn't the pilot");
        need(helper, crew.get(0).zza == 0.0F, "the W he held before he got in still counts");
        need(helper, plane.getControllingPassenger() == null, "a client would be let move her itself");
        for (int i = 0; i < 4; i++) {
            Vec3 seat = plane.at(EmilyEntity.SEATS[i]);
            plane.positionRider(crew.get(i));
            near(helper, "seat " + i, crew.get(i).position().distanceTo(seat), 0.0, 0.05);
        }
        int start = plane.tickCount;
        crew.get(1).zza = 1.0F;
        crew.get(1).xxa = 1.0F;
        helper.onEachTick(() -> {
            if (plane.isRemoved()) {
                return;
            }
            int t = plane.tickCount - start;
            if (t < 15) {
                crew.get(0).zza = 1.0F;         // (held from walking up to her, and let go: she isn't off)
            } else if (t < 40) {
                crew.get(0).zza = 0.0F;
            } else if (t == 40) {
                near(helper, "the co-pilot's W, or the pilot's as he got in, moved her", plane.position().distanceTo(at), 0.0, 0.15);
                plane.setFreeLook(crew.get(1), true);
                crew.get(0).zza = 1.0F;
                crew.get(0).xxa = -1.0F;        // (D: to the right)
            } else if (t > 40 && t < 100) {
                crew.get(0).zza = 1.0F;
                crew.get(0).xxa = -1.0F;
            } else if (t == 100) {
                need(helper, plane.getZ() > at.z + 5.0, "the pilot's W didn't move her");
                need(helper, plane.getYRot() > 5.0F, "the pilot's D didn't turn her right: " + plane.getYRot());
                Vec3 v = plane.getAircraftVelocity();
                near(helper, "her velocity", v.horizontalDistance(), plane.getCurrentSpeed() / 20.0, 0.001);
                need(helper, plane.getFlightDirection().dot(Vec3.directionFromRotation(0.0F, plane.getYRot())) > 0.99, "her direction isn't her heading");
                need(helper, plane.getTailPosition().subtract(plane.position()).dot(plane.getFlightDirection()) < -12.0, "her tail isn't behind her");
                // the co-pilot can't touch her cruise control, the pilot can
                plane.nextCruise(crew.get(1));
                need(helper, plane.getCruise() == 0, "the co-pilot set her cruise control");
                plane.nextCruise(crew.get(0));
                plane.nextCruise(crew.get(0));
                need(helper, plane.getCruise() == 55, "the pilot's second press set it to " + plane.getCruise());
                // saved and loaded
                CompoundTag tag = new CompoundTag();
                plane.saveWithoutId(tag);
                EmilyEntity again = ModEntities.EMILY.get().create(level);
                again.load(tag);
                near(helper, "loaded: speed", again.getCurrentSpeed(), plane.getCurrentSpeed(), 0.001);
                need(helper, again.getCruise() == 55, "loaded: cruise control " + again.getCruise());
                near(helper, "loaded: rpm", again.getCurrentRPM(), plane.getCurrentRPM(), 0.001);
                near(helper, "loaded: health", again.getHealth(), plane.getHealth(), 0.001);
                near(helper, "loaded: heading", again.getYRot(), plane.getYRot(), 0.001);
                crew.forEach(Entity::stopRiding);
                need(helper, plane.getPilot() == null, "still has a pilot");
                need(helper, !plane.isRemoved(), "gone when her crew left");
                // nobody aboard: a couple of good blows and she's her item again
                plane.hurt(level.damageSources().playerAttack(crew.get(0)), 7.0F);
                need(helper, plane.isRemoved(), "couldn't be picked up again");
                // a blast strikes every part of her, but counts once
                EmilyEntity struck = plane(helper, 0.0, rest(helper), 20.0, 0.0F);
                float whole = struck.getHealth();
                for (EmilyPart each : struck.getParts()) {
                    each.hurt(level.damageSources().explosion(null, null), 10.0F);
                }
                near(helper, "health after a blast of 10", struck.getHealth(), whole - 10.0F, 0.01);
                struck.discard();
                need(helper, !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, plane.getBoundingBox().inflate(4.0),
                        e -> e.getItem().is(ModItems.EMILY.get())).isEmpty(), "left no item");
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, plane.getBoundingBox().inflate(4.0)).forEach(Entity::discard);
                crew.forEach(Entity::discard);
                undo.run();
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_crash", timeoutTicks = 900)
    public static void aWallStopsHerAndIsLeftStanding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Runnable undo = lane(helper, -20, 80, 14);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        // a post in the way of her right wingtip alone (she heads south: her right is west)
        BlockPos post = base.offset(-17, DEPTH + 1, 50);
        for (int y = 0; y < 9; y++) {
            level.setBlock(post.above(y), Blocks.OBSIDIAN.defaultBlockState(), 2);
        }
        EmilyEntity plane = plane(helper, 0.0, rest(helper), 0.0, 0.0F);
        plane.autopilot(true, false, 0.0, 0.0);
        double[] fastest = {0.0};
        helper.onEachTick(() -> {
            if (plane.isRemoved()) {
                return;
            }
            fastest[0] = Math.max(fastest[0], plane.getCurrentSpeed());
            if (plane.tickCount == 420) {
                need(helper, fastest[0] > 10.0 && fastest[0] < 20.0, "she should have hit it at about 13 blocks a second: fastest " + fastest[0]);
                need(helper, !plane.isAirborne(), "stopped by a wall, she took off all the same");
                need(helper, plane.getZ() < post.getZ() - 2.0, "her wing went through it: " + (plane.getZ() - post.getZ()));
                float whole = com.npjt25.godzillaminusone.Config.EMILY_HEALTH.get().floatValue();
                need(helper, plane.getHealth() < whole && plane.getHealth() > whole * 0.5F, "her health after it: " + plane.getHealth());
                for (int y = 0; y < 9; y++) {
                    need(helper, level.getBlockState(post.above(y)).is(Blocks.OBSIDIAN), "she broke it");
                    level.setBlock(post.above(y), Blocks.AIR.defaultBlockState(), 2);
                }
                plane.discard();
                undo.run();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ as a client has her

    /**
     * How far she goes in a tick, on a client, changes by next to nothing from one to the next at a steady speed, however the
     * server's words of her come: a frame taking as long as nine ticks and all of them read at once, frames of all lengths
     * one after another, a server that hangs and then hurries. (Before each had its tick with it, a frame of four had her
     * shoot on by 1.1 blocks at 1.27 a tick, and a server three ticks late pulled her back as far.)
     */
    @GameTest(template = FLOOR, batch = "gmo_emily")
    public static void sheFliesEvenlyHoweverTheServersWordComes(GameTestHelper helper) {
        double[] even = server(1000, 0.0, 0.0);
        Object[][] all = {{"all on time", even, new int[] {1}}, {"a frame of 4 every so often", even, new int[] {1, 1, 1, 1, 4}},
                {"frames of 1 to 5", even, new int[] {3, 1, 5, 2, 1, 4, 1, 2}}, {"frames of 9", even, new int[] {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 9}},
                {"a server hanging for 3 ticks", server(150, 3.0, 0.8), new int[] {1}}, {"for 8", server(150, 8.0, 0.6), new int[] {1}},
                {"for 5, and frames of 1 to 3", server(150, 5.0, 0.7), new int[] {1, 3, 1, 2}}};
        for (double speed : new double[] {0.02, 0.6, 1.27, 3.2}) {
            for (Object[] one : all) {
                double most = hitch((double[]) one[1], (int[]) one[2], new Vec3(0.6, 0.2, 0.7746).scale(speed));
                need(helper, most < 0.2 * speed, one[0] + ", at " + speed + " blocks a tick: she goes " + most + " more or less from one tick to the next");
            }
        }
        helper.succeed();
    }

    /** When each of the server's ticks is over, in ticks: from {@code at} on it hangs for {@code hang}, and takes {@code each} for every one it's behind with. */
    private static double[] server(int at, double hang, double each) {
        double[] over = new double[460];
        double now = 0.0;
        for (int i = 0; i < over.length; i++) {
            now = i == at ? now + hang : now;
            now = Math.max(now + (i >= at ? each : 0.05), i + 1.0);
            over[i] = now;
        }
        return over;
    }

    /**
     * The most she goes further or less far in a tick on a client than in the one before, flying at {@code v} blocks a tick:
     * the server's ticks over at {@code over}, each frame as long as {@code frames} has them, over and over (ticks).
     * Everything that's come is read as a frame begins; then its ticks go by. (Over 1000: she isn't where she's to be.)
     */
    private static double hitch(double[] over, int[] frames, Vec3 v) {
        EmilyTrack track = new EmilyTrack();
        Vec3 at = Vec3.ZERO;
        double before = Double.NaN;
        double worst = 0.0;
        int heard = 0;
        int ticks = 0;
        for (int f = 0; ticks < 390; f++) {
            int frame = frames[f % frames.length];
            for (; heard < over.length && over[heard] <= ticks + frame - 0.45; heard++) {
                track.told(v.scale(heard + 1.0));
                track.stamped(heard + 1);
            }
            for (int i = 0; i < frame; i++) {
                Vec3 is = track.next(at, v);
                double gone = is.distanceTo(at);
                at = is;
                if (++ticks > 60) {
                    worst = Double.isNaN(before) ? worst : Math.max(worst, Math.abs(gone - before));
                    before = gone;
                }
            }
        }
        double off = at.distanceTo(v.scale(ticks));
        return off > 4.0 * v.length() + 0.5 ? 1000.0 + off : worst;
    }
}
