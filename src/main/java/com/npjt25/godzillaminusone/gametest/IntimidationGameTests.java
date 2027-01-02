package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.IntimidationAudio;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Minus Zero's underwater intimidation display: the owner's recording measured (its 10 ms levels, its loud stretches
 * and quiet ones), his glow following it; who sets it off (a player with his eyes under water, near enough, in his
 * sight; not one at the surface, standing in the shallows, in a pocket of air, in a boat, a spectator, nor anyone when
 * he isn't under water himself or is busy with his breath); and the display itself, start to finish: its target the
 * nearest, its slow swimming that keeps its distance, broken off as the player comes up for air, as he's hit, as the
 * player dies; run to its end, his turning away; the wait before another, saved with him.
 * <p>(Up at Y 200, clear of the ground: a tank of water open to the sky, Minus Zero on a slab of stone 30 blocks off,
 * his AI off, treated as under water himself: the test's pocket of ground has no sea deep enough for him to swim in.)
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class IntimidationGameTests {
    private static final String FLOOR = "test_floor";
    /** How far off Minus Zero stands from the middle of the tank (east of it). */
    private static final double OFF = 30.0;

    /** The levels the owner gave for the recording's loud stretches (from, to, seconds; its loudest, dBFS). */
    private static final double[][] LOUD = {
            {0.50, 1.23, -8.61}, {1.78, 2.62, -4.88}, {5.35, 7.13, -1.21}, {7.77, 8.86, -5.61}, {12.58, 14.25, -0.44},
            {14.79, 15.93, -3.60}, {16.63, 19.18, -6.32}, {22.96, 23.05, -10.72}, {24.90, 25.38, -8.95},
            {25.74, 27.63, -4.90}, {33.99, 34.54, -7.49}};

    /**
     * The envelope: the recording measured in 10 ms windows (3573 of them, 35.73 s), its loudest -0.44 dBFS 13.36 s in;
     * each loud stretch the owner listed at the level they gave; the quiet between them below -12 dBFS. Its brightness:
     * nothing below -12, 10% a dB above it, all of it from -2. His glow follows it: his plates and eyes lit together
     * as it passes -12, brightest in the loudest stretch (12.58-14.25 s), dark in the quiet ones, his eyes a little
     * slower to go out; done once the recording (and the closing one) is (715 ticks; 867 with the closing one).
     */
    @GameTest(template = FLOOR, batch = "gmo_intimidation_audio", timeoutTicks = 20)
    public static void hisGlowFollowsTheRecording(GameTestHelper helper) {
        IntimidationAudio.Recording rec = IntimidationAudio.main();
        helper.assertTrue(rec.levelsDb.length == 3573 && Math.abs(rec.seconds - 35.72875) < 1.0E-4,
                "3573 windows, 35.72875 s: " + rec.levelsDb.length + ", " + rec.seconds);
        helper.assertTrue(Math.abs(rec.peakDb + 0.44F) < 0.01F && Math.abs(rec.peakSeconds - 13.36) < 0.02,
                "its loudest, -0.44 dBFS at 13.36 s: " + rec.peakDb + " at " + rec.peakSeconds);
        for (double[] loud : LOUD) {
            float most = loudest(rec, loud[0], loud[1]);
            helper.assertTrue(Math.abs(most - loud[2]) < 0.02, "loudest " + loud[0] + "-" + loud[1] + " s: " + loud[2] + " dBFS, was " + most);
        }
        for (double[] quiet : new double[][] {{2.70, 5.30}, {19.60, 22.90}, {35.00, 35.70}}) {
            float most = loudest(rec, quiet[0], quiet[1]);
            helper.assertTrue(most < -12.0F, "quiet " + quiet[0] + "-" + quiet[1] + " s, below -12 dBFS: " + most);
        }
        float[][] curve = {{-20.0F, 0.0F}, {-12.0F, 0.0F}, {-11.0F, 0.1F}, {-7.0F, 0.5F}, {-3.0F, 0.9F}, {-2.0F, 1.0F}, {-0.44F, 1.0F}};
        for (float[] c : curve) {
            float b = IntimidationAudio.brightness(c[0], -12.0F, -2.0F);
            helper.assertTrue(Math.abs(b - c[1]) < 1.0E-4F, c[0] + " dBFS: brightness " + c[1] + ", was " + b);
        }
        // (the config's defaults: dorsal 40/60/300 ms, eyes 30/80/450)
        IntimidationAudio.Envelope plates = IntimidationAudio.envelope(false, -12.0F, -2.0F, 40, 60, 300);
        IntimidationAudio.Envelope eyes = IntimidationAudio.envelope(false, -12.0F, -2.0F, 30, 80, 450);
        double brightest = 0.0;
        double when = 0.0;
        for (double t = 0.0; t < rec.seconds; t += 0.01) {
            if (plates.at(t) > brightest) {
                brightest = plates.at(t);
                when = t;
            }
        }
        helper.assertTrue(brightest > 0.97 && when >= 12.58 && when <= 14.30, "brightest in the loudest stretch: " + brightest + " at " + when);
        for (double[] quiet : new double[][] {{3.60, 5.30}, {20.20, 22.90}}) {
            for (double t = quiet[0]; t < quiet[1]; t += 0.01) {
                helper.assertTrue(plates.at(t) == 0.0F && eyes.at(t) == 0.0F, "dark in the quiet at " + t + ": " + plates.at(t) + ", " + eyes.at(t));
            }
        }
        // lit together as it first passes -12 dBFS
        double first = -1.0;
        for (int i = 0; i < rec.levelsDb.length && first < 0.0; i++) {
            if (rec.levelsDb[i] > -12.0F) {
                first = i * IntimidationAudio.WINDOW;
            }
        }
        helper.assertTrue(first > 0.45 && plates.at(first - 0.02) < 1.0E-4F && eyes.at(first - 0.02) < 1.0E-4F
                && plates.at(first + 0.03) > 0.05F && eyes.at(first + 0.03) > 0.05F, "both lit as it passes -12 dBFS (" + first + " s), not before");
        // after its loudest, his eyes go out more slowly than his plates
        double after = 14.40;
        helper.assertTrue(eyes.at(after) > plates.at(after), "his eyes slower to go out: " + eyes.at(after) + " / " + plates.at(after));
        helper.assertTrue(IntimidationAudio.ticks(false) == 715 && IntimidationAudio.ticks(true) == 715 + 152,
                "715 ticks (867 with the closing recording): " + IntimidationAudio.ticks(false) + ", " + IntimidationAudio.ticks(true));
        helper.assertTrue(plates.at(rec.seconds + 1.0) == 0.0F && eyes.at(rec.seconds + 1.0) == 0.0F, "no glow once it's over");
        helper.succeed();
    }

    private static float loudest(IntimidationAudio.Recording rec, double from, double to) {
        float most = IntimidationAudio.SILENCE;
        for (int i = (int) Math.round(from / IntimidationAudio.WINDOW); i <= (int) Math.round(to / IntimidationAudio.WINDOW); i++) {
            most = Math.max(most, rec.levelsDb[Math.min(i, rec.levelsDb.length - 1)]);
        }
        return most;
    }

    // ------------------------------------------------------------------ the tank, him and the players

    /** The tank's middle (its floor's top: a player's feet there). */
    private static BlockPos tank(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
        return new BlockPos(base.getX(), 200, base.getZ());
    }

    /** A tank of water, 7 across and 4 deep inside, glass round it, open to the sky; a slab of stone where he stands. */
    private static void build(ServerLevel level, BlockPos c, boolean set) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(c.offset(x, -1, z), set ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                boolean wall = Math.abs(x) == 4 || Math.abs(z) == 4;
                for (int y = 0; y <= 5; y++) {
                    level.setBlock(c.offset(x, y, z), !set || y >= 4 && !wall ? Blocks.AIR.defaultBlockState()
                            : wall ? (y <= 4 ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState()) : Blocks.WATER.defaultBlockState(), 2);
                }
            }
        }
        BlockPos stand = c.offset((int) OFF, 0, 0);
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                level.setBlock(stand.offset(x, -1, z), set ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static Runnable force(ServerLevel level, BlockPos at, int r) {
        List<long[]> forced = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (level.setChunkForced((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz, true)) {
                    forced.add(new long[] {(at.getX() >> 4) + dx, (at.getZ() >> 4) + dz});
                }
            }
        }
        return () -> forced.forEach(f -> level.setChunkForced((int) f[0], (int) f[1], false));
    }

    /** A player (not a spectator, unless {@code spectator}; not in creative) at {@code at}. */
    private static Player player(ServerLevel level, Vec3 at, boolean spectator) {
        Player p = new Player(level, BlockPos.containing(at), 0.0F, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "diver")) {
            @Override
            public boolean isSpectator() {
                return spectator;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        p.setPos(at.x, at.y, at.z);
        return p;
    }

    private static GodzillaMinusZeroEntity zero(ServerLevel level, BlockPos c) {
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        zero.moveTo(c.getX() + 0.5 + OFF, c.getY(), c.getZ() + 0.5, 90.0F, 0.0F);
        level.addFreshEntity(zero);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        zero.setSubmergedForTests(true);
        zero.setIntimidationCooldown(0);
        return zero;
    }

    /** Waits for the chunks round the tank and his slab to tick, then runs {@code then}. */
    private static void whenReady(GameTestHelper helper, BlockPos c, Runnable then) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> spots = List.of(c, c.offset((int) OFF, 0, 0));
        boolean[] ran = {false};
        helper.onEachTick(() -> {
            if (!ran[0] && ChunkWaits.notTicking(level, spots).isEmpty()) {
                ran[0] = true;
                then.run();
            }
        });
    }

    /** His glow's pictures (tools/make_intimidation.py --textures) fit his skin as it is now: made for an earlier one, nothing on him lit up. */
    @GameTest(template = FLOOR, batch = "gmo_intimidation_pictures")
    public static void hisGlowFitsHisSkin(GameTestHelper helper) {
        BufferedImage charged = picture("_charged_glow");
        BufferedImage plates = picture("_intimidation_plates");
        BufferedImage skin = picture("");
        BufferedImage eyes = picture("_intimidation_eyes");
        int lit = 0;
        for (int x = 0; x < skin.getWidth(); x++) {
            for (int y = 0; y < skin.getHeight(); y++) {
                helper.assertTrue(charged.getRGB(x, y) >>> 24 < 128 || brightest(charged.getRGB(x, y)) < 40 || brightest(plates.getRGB(x, y)) > 0,
                        "his plates glow in his charge at " + x + ", " + y + ", and not in his display");
                if (eyes.getRGB(x, y) >>> 24 > 0) {
                    lit++;
                    int rgb = skin.getRGB(x, y);
                    helper.assertTrue((rgb >> 16 & 255) - (rgb & 255) > 70, "what lights up at " + x + ", " + y + " isn't the gold of his eyes");
                }
            }
        }
        helper.assertTrue(lit > 0, "his eyes light up");
        helper.succeed();
    }

    private static int brightest(int rgb) {
        return Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
    }

    private static BufferedImage picture(String which) {
        try (InputStream in = IntimidationGameTests.class.getResourceAsStream("/assets/godzillaminusone/textures/entity/godzilla_minus_zero" + which + ".png")) {
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** In a sea only 14 blocks deep, as most of Minecraft's are, he wades; for a diver he lies down and swims, so there's something to see. */
    @GameTest(template = FLOOR, batch = "gmo_intimidation_shallow", timeoutTicks = 400)
    public static void heSwimsHisDisplayWhereHedOnlyWade(GameTestHelper helper) {
        Runnable drain = ShinseiMaruGameTests.water(helper, -14, -14, 14, 14, 14);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        ServerLevel level = helper.getLevel();
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        zero.moveTo(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5, 0.0F, 0.0F);
        zero.skipIntro();
        level.addFreshEntity(zero);
        Player diver = player(level, new Vec3(base.getX() + 11.5, base.getY() + 6.0, base.getZ() + 11.5), false);
        boolean[] shown = {false};
        helper.onEachTick(() -> {
            if (!shown[0]) {
                if (helper.getTick() < 60 || !zero.isActive() || !zero.onGround()) {
                    return;
                }
                helper.assertTrue(zero.submerged() && !zero.isSwimmingAtSurface(), "14 blocks deep he should be wading, but under water enough for his display");
                String why = zero.displayNow(diver);
                if ("display_busy".equals(why)) {
                    return;     // (finishing a roar or a blow first, as he should)
                }
                helper.assertTrue(why == null && zero.intimidationOn(), "he should begin his display: " + why);
                shown[0] = true;
            } else if (zero.isSwimmingAtSurface()) {
                zero.discard();
                drain.run();
                helper.succeed();
            }
        });
    }

    /**
     * Who sets it off: a player under water, eyes and all, 30 blocks off in his sight, yes; at the surface, standing
     * in the shallows with his head out, in a pocket of air, in a boat, a spectator, out of range (120 blocks), out of
     * his sight (the tank roofed over), no. Nor anyone while he isn't under water, or charging his breath. Minus One
     * has no display.
     */
    @GameTest(template = FLOOR, batch = "gmo_intimidation_who", timeoutTicks = 300)
    public static void onlyAPlayerUnderWaterSetsItOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = tank(helper);
        Runnable release = force(level, c.offset((int) OFF / 2, 0, 0), 3);
        build(level, c, true);
        GodzillaMinusZeroEntity zero = zero(level, c);
        whenReady(helper, c, () -> {
            try {
                Vec3 deep = Vec3.atBottomCenterOf(c);
                Player diver = player(level, deep, false);
                helper.assertTrue(GodzillaMinusZeroEntity.eyesUnderWater(diver), "the diver's eyes are under water");
                // (wherever in a block of water his eyes are: coming up past the top of one used to count as surfacing)
                Player rising = player(level, deep.add(0.0, 1.95 - diver.getEyeHeight(), 0.0), false);
                helper.assertTrue(GodzillaMinusZeroEntity.eyesUnderWater(rising), "his eyes near the top of a block, water above it: still under water");
                helper.assertTrue(zero.readyToIntimidate(), "he's free to start it (on, under water, nothing else on)");
                helper.assertTrue(zero.wouldIntimidate(diver), "a player under water, 30 blocks off, in his sight, sets it off");
                // at the surface
                Player swimmer = player(level, deep.add(0.0, 2.5, 0.0), false);
                helper.assertTrue(!GodzillaMinusZeroEntity.eyesUnderWater(swimmer) && !zero.wouldIntimidate(swimmer),
                        "swimming at the surface, his head out: no");
                // standing on a pillar in the shallows of it, his head out of the water
                BlockPos pillar = c.offset(2, 0, 2);
                for (int y = 0; y <= 2; y++) {
                    level.setBlock(pillar.above(y), Blocks.STONE.defaultBlockState(), 2);
                }
                Player wader = player(level, Vec3.atBottomCenterOf(pillar.above(3)), false);
                helper.assertTrue(!zero.wouldIntimidate(wader), "standing in the shallows, his head out: no");
                // a diving bell: a pocket of air his head's in
                BlockPos bell = c.offset(-2, 1, -2);
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        level.setBlock(bell.offset(x, 0, z), Blocks.GLASS.defaultBlockState(), 2);
                    }
                }
                level.setBlock(bell.above(), Blocks.GLASS.defaultBlockState(), 2);
                level.setBlock(bell, Blocks.AIR.defaultBlockState(), 2);
                Player belled = player(level, Vec3.atBottomCenterOf(bell.below()), false);
                helper.assertTrue(!GodzillaMinusZeroEntity.eyesUnderWater(belled) && !zero.wouldIntimidate(belled),
                        "in a pocket of air under the water: no");
                // in a boat
                Boat boat = EntityType.BOAT.create(level);
                boat.moveTo(deep.x, deep.y + 3.5, deep.z);
                level.addFreshEntity(boat);
                Player boater = player(level, deep, false);
                boater.startRiding(boat, true);
                helper.assertTrue(boater.getVehicle() == boat && !zero.wouldIntimidate(boater), "in a boat: no");
                boater.stopRiding();
                boat.discard();
                // a spectator
                helper.assertTrue(!zero.wouldIntimidate(player(level, deep, true)), "a spectator: no");
                // dead
                Player dead = player(level, deep, false);
                dead.setHealth(0.0F);
                helper.assertTrue(!zero.wouldIntimidate(dead), "dead: no");
                // out of range
                Vec3 was = zero.position();
                zero.setPos(was.x + 90.0, was.y, was.z);
                helper.assertTrue(!zero.wouldIntimidate(diver), "120 blocks off: no");
                zero.setPos(was.x, was.y, was.z);
                helper.assertTrue(zero.wouldIntimidate(diver), "30 blocks off again: yes");
                // out of his sight: the tank roofed over with stone
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        level.setBlock(c.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 2);
                    }
                }
                helper.assertTrue(!zero.wouldIntimidate(diver) || !Config.INTIMIDATION_LINE_OF_SIGHT.get(), "out of his sight: no");
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        level.setBlock(c.offset(x, 4, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                helper.assertTrue(zero.wouldIntimidate(diver), "in his sight again: yes");
                // the nearest player who'd set it off is the one it's for
                Player further = player(level, deep.add(-3.0, 0.0, 0.0), false);
                Player spectator = player(level, deep.add(3.0, 0.0, 0.0), true);
                helper.assertTrue(zero.intimidationCandidate(List.of(further, spectator, diver, swimmer)) == diver,
                        "the nearest player under water (not a spectator nearer, nor one at the surface)");
                // he isn't under water himself
                zero.setSubmergedForTests(false);
                helper.assertTrue(!zero.readyToIntimidate(), "not while he's out of the water");
                zero.setSubmergedForTests(null);
                helper.assertTrue(!zero.submerged() && !zero.readyToIntimidate(), "standing on dry stone he isn't under water");
                zero.setSubmergedForTests(true);
                // charging his breath
                zero.startCharging();
                helper.assertTrue(zero.inScriptedAction() && !zero.readyToIntimidate(), "not while he's charging his breath");
                zero.cancelBreath();
                // Minus One
                GodzillaEntity one = ModEntities.GODZILLA.get().create(level);
                helper.assertTrue(!(one instanceof GodzillaMinusZeroEntity) && !one.isIntimidating(), "Minus One has no display");
                one.discard();
                zero.discard();
                build(level, c, false);
                release.run();
                helper.succeed();
            } catch (RuntimeException e) {
                zero.discard();
                build(level, c, false);
                release.run();
                throw e;
            }
        });
    }

    /**
     * His display, start to finish: started for the player, its timeline (when, which one, for whom) on him for the
     * clients; swimming slowly (the config's 35%), backing off to his preferred 40 blocks when nearer than 22; broken
     * off as the player comes up for air (fading out over a second, then the 2-minute wait); broken off as he's hit; as
     * the player dies; run to its end, he turns away (watching a moment, then swimming off) and waits 2 minutes before
     * another, a wait saved with him.
     */
    @GameTest(template = FLOOR, batch = "gmo_intimidation_course", timeoutTicks = 400)
    public static void hisDisplayStartToFinish(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = tank(helper);
        Runnable release = force(level, c.offset((int) OFF / 2, 0, 0), 3);
        build(level, c, true);
        GodzillaMinusZeroEntity zero = zero(level, c);
        Vec3 deep = Vec3.atBottomCenterOf(c);
        Player diver = player(level, deep, false);
        int fade = GodzillaMinusZeroEntity.INTIMIDATION_FADE;
        int cooldown = Config.INTIMIDATION_COOLDOWN.get();
        long[] t0 = {-1};
        int[] step = {0};
        Runnable done = () -> {
            zero.discard();
            build(level, c, false);
            release.run();
        };
        helper.onEachTick(() -> {
            try {
                if (t0[0] < 0) {
                    if (!ChunkWaits.notTicking(level, List.of(c, c.offset((int) OFF, 0, 0))).isEmpty()) {
                        return;
                    }
                    t0[0] = helper.getTick();
                }
                long t = helper.getTick() - t0[0];
                switch (step[0]) {
                    case 0 -> {
                        helper.assertTrue(zero.wouldIntimidate(diver), "the diver sets it off");
                        zero.startIntimidation(diver);
                        helper.assertTrue(zero.intimidationOn() && zero.isIntimidating() && zero.intimidationTargetId() == diver.getId()
                                && zero.intimidationSequence() == 1 && zero.intimidationStart() == (int) level.getGameTime()
                                && zero.intimidationCancelled() < 0 && zero.intimidationEnding() == Config.INTIMIDATION_ENDING.get(),
                                "on, for the diver, from now: its timeline on him for the clients");
                        helper.assertTrue(!zero.readyToIntimidate(), "one display at a time");
                        step[0] = 1;
                    }
                    case 1 -> {
                        if (t < 5) {
                            return;
                        }
                        helper.assertTrue(zero.intimidationOn() && zero.intimidationCancelled() < 0 && zero.intimidationTicks() >= 4,
                                "still on: " + zero.intimidationTicks());
                        // his swimming: 30 blocks off, slowly round him (or still, watching)
                        zero.intimidationSwimForTests();
                        double speed = zero.getMoveControl().getSpeedModifier();
                        Vec3 want = new Vec3(zero.getMoveControl().getWantedX(), deep.y, zero.getMoveControl().getWantedZ());
                        double out = want.subtract(deep).horizontalDistance();
                        helper.assertTrue(speed == 0.0 && want.subtract(zero.position()).horizontalDistance() < 0.01
                                        || Math.abs(speed - Config.INTIMIDATION_SWIM_SPEED.get()) < 1.0E-9 && out >= 29.9 && out <= 60.1,
                                "slowly round him, 30 to 60 off (or still): speed " + speed + ", " + out + " off");
                        // nearer than 22: he backs off to 40
                        Vec3 was = zero.position();
                        zero.setPos(deep.x + 12.0, was.y, deep.z);
                        zero.intimidationSwimForTests();
                        speed = zero.getMoveControl().getSpeedModifier();
                        out = new Vec3(zero.getMoveControl().getWantedX(), deep.y, zero.getMoveControl().getWantedZ()).subtract(deep).horizontalDistance();
                        zero.setPos(was.x, was.y, was.z);
                        helper.assertTrue(Math.abs(speed - Config.INTIMIDATION_SWIM_SPEED.get()) < 1.0E-9
                                        && Math.abs(out - Config.INTIMIDATION_PREFERRED_DISTANCE.get()) < 0.5,
                                "too near, he backs off slowly to 40: speed " + speed + ", " + out + " off");
                        // up for air
                        diver.setPos(deep.x, deep.y + 2.5, deep.z);
                        step[0] = 2;
                    }
                    case 2 -> {
                        helper.assertTrue(zero.intimidationOn() && zero.intimidationCancelled() >= 0 && zero.isIntimidating(),
                                "the diver up for air: it's broken off, fading out");
                        step[0] = 3;
                        t0[0] = helper.getTick();
                    }
                    case 3 -> {
                        if (t < fade - 2) {
                            helper.assertTrue(zero.intimidationOn(), "fading out over a second");
                            return;
                        }
                        if (t < fade + 2) {
                            return;
                        }
                        helper.assertTrue(!zero.intimidationOn() && !zero.isIntimidating() && zero.turnAwayTicks() == 0,
                                "over after a second's fade (no turning away: broken off)");
                        helper.assertTrue(zero.intimidationCooldown() > cooldown - 5 && !zero.readyToIntimidate(),
                                "2 minutes before another: " + zero.intimidationCooldown());
                        // hit
                        diver.setPos(deep.x, deep.y, deep.z);
                        zero.setIntimidationCooldown(0);
                        zero.startIntimidation(diver);
                        helper.assertTrue(zero.intimidationSequence() == 2, "a second display");
                        zero.hurt(level.damageSources().playerAttack(diver), 1.0F);
                        helper.assertTrue(zero.intimidationCancelled() >= 0, "hit, he breaks it off at once");
                        step[0] = 4;
                        t0[0] = helper.getTick();
                    }
                    case 4 -> {
                        if (t < fade + 2) {
                            return;
                        }
                        helper.assertTrue(!zero.intimidationOn(), "over after its fade");
                        // the player dies
                        zero.setIntimidationCooldown(0);
                        zero.startIntimidation(diver);
                        diver.setHealth(0.0F);
                        step[0] = 5;
                    }
                    case 5 -> {
                        helper.assertTrue(zero.intimidationCancelled() >= 0, "the diver dead: broken off");
                        diver.setHealth(diver.getMaxHealth());
                        step[0] = 6;
                        t0[0] = helper.getTick();
                    }
                    case 6 -> {
                        if (t < fade + 2) {
                            return;
                        }
                        helper.assertTrue(!zero.intimidationOn(), "over after its fade");
                        // run to its end
                        zero.setIntimidationCooldown(0);
                        zero.startIntimidation(diver);
                        zero.setIntimidationTicksForTests(IntimidationAudio.ticks(zero.intimidationEnding()) - 3);
                        step[0] = 7;
                        t0[0] = helper.getTick();
                    }
                    case 7 -> {
                        if (t < 4) {
                            return;
                        }
                        helper.assertTrue(!zero.intimidationOn() && zero.isIntimidating() && zero.turnAwayTicks() > 0
                                        && zero.turnAwayTicks() <= GodzillaMinusZeroEntity.TURN_AWAY_TICKS,
                                "run to its end with its recording: over, and he's turning away (" + zero.turnAwayTicks() + ")");
                        helper.assertTrue(zero.intimidationCooldown() > cooldown - 5 && !zero.readyToIntimidate(), "2 minutes before another");
                        CompoundTag tag = new CompoundTag();
                        zero.addAdditionalSaveData(tag);
                        helper.assertTrue(tag.getInt("IntimidationCooldown") > cooldown - 5, "the wait saved with him: " + tag.getInt("IntimidationCooldown"));
                        step[0] = 8;
                        t0[0] = helper.getTick();
                    }
                    case 8 -> {
                        if (zero.turnAwayTicks() > 0) {
                            helper.assertTrue(t <= GodzillaMinusZeroEntity.TURN_AWAY_TICKS, "he's done turning away by now");
                            return;
                        }
                        helper.assertTrue(!zero.isIntimidating(), "free again (but for the wait)");
                        done.run();
                        helper.succeed();
                    }
                    default -> {
                    }
                }
            } catch (RuntimeException e) {
                done.run();
                throw e;
            }
        });
    }
}
