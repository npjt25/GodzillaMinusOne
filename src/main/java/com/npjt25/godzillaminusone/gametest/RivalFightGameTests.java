package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.Rivals;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Godzilla Minus Zero's fight with King Ghidorah: every third blow that lands drives the one it lands on back 40 blocks;
 * slammed or dropped by King Ghidorah he goes straight down (never up over him again); brought down, he's bitten 6
 * times where he lies, and scarred for good; and his breath spent on G-Ghidorah, he looks down 5 s, and then roars.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class RivalFightGameTests {
    private static final String FLOOR = "test_floor";

    /** How high up they fight: the tests' own pockets are deep under the ground of an ordinary world, and small. */
    private static final int SKY = 250;

    /**
     * A platform up in the open air over the test, chunks {@code across}, {@code behind} and {@code ahead} of it, loaded
     * and ticking till {@link #close}; of bedrock, so nothing they do goes through it.
     */
    private static final class Ground {
        private final ServerLevel level;
        private final List<BlockPos> spots = new ArrayList<>();

        Ground(GameTestHelper helper, int across, int behind, int ahead) {
            this.level = helper.getLevel();
            BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
            for (int x = -across; x <= across; x++) {
                for (int z = -behind; z <= ahead; z++) {
                    int cx = (base.getX() >> 4) + x;
                    int cz = (base.getZ() >> 4) + z;
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, SKY, cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);      // (loaded, by the time it's back)
            lay(Blocks.BEDROCK);
        }

        private void lay(Block block) {
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, -1, -8), p.offset(7, -1, 7))) {
                    this.level.setBlock(at, block.defaultBlockState(), 2);
                }
            }
        }

        boolean ready() {
            return ChunkWaits.notTicking(this.level, this.spots).isEmpty();
        }

        void close() {
            lay(Blocks.AIR);
            this.spots.forEach(p -> this.level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
            Destruction.stopBlasts(this.level);
        }
    }

    private static void clear(GameTestHelper helper) {
        Vec3 at = helper.absoluteVec(new Vec3(4, 0, 4));
        at = new Vec3(at.x, SKY, at.z);
        for (Entity e : helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(at, at).inflate(600.0),
                e -> e instanceof KingGhidorahEntity || e instanceof GodzillaEntity
                        || e instanceof com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity)) {
            e.discard();
        }
    }

    private static <T extends Entity> T put(GameTestHelper helper, EntityType<T> type, double ahead, float yaw) {
        T e = type.create(helper.getLevel());
        if (e == null) {
            throw new IllegalStateException("no " + type);
        }
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 0.0, 4.5 + ahead));
        e.moveTo(at.x, SKY, at.z, yaw, 0.0F);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    private static GodzillaMinusZeroEntity zero(GameTestHelper helper, double ahead, float yaw) {
        GodzillaMinusZeroEntity zero = put(helper, ModEntities.GODZILLA_MINUS_ZERO.get(), ahead, yaw);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        return zero;
    }

    private static KingGhidorahEntity ghidorah(GameTestHelper helper, double ahead, float yaw) {
        KingGhidorahEntity g = put(helper, ModEntities.KING_GHIDORAH.get(), ahead, yaw);
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        g.setDigs(false);
        return g;
    }

    private static double apart(Entity a, Entity b) {
        return a.position().subtract(b.position()).horizontalDistance();
    }

    // ------------------------------------------------------------------ how he moves, what he minds

    /** So much of him takes a while to get going, to come round and to stop: never all at once, never past where he's turning to. */
    @GameTest(template = FLOOR, batch = "gmo_fight_momentum", timeoutTicks = 40)
    public static void heGathersPaceAndPullsUp(GameTestHelper helper) {
        clear(helper);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        zero.setOnGround(true);
        double full = zero.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        float turned = 0.0F;
        float before = 0.0F;
        for (int i = 0; i < 60; i++) {
            zero.getMoveControl().setWantedPosition(zero.getX() - 100.0, zero.getY(), zero.getZ(), 1.0);       // (west of him: 90 degrees to his right)
            zero.getMoveControl().tick();
            float yaw = net.minecraft.util.Mth.wrapDegrees(zero.getYRot());
            helper.assertTrue(Math.abs(yaw - before - turned) < 1.5F, "his turning gathers and eases: " + turned + " then " + (yaw - before) + " at " + i);
            turned = yaw - before;
            before = yaw;
            helper.assertTrue(yaw < 90.5F, "round to it, not past it: " + yaw);
            if (i == 0) {
                helper.assertTrue(zero.getSpeed() < full * 0.2, "no full pace from a standstill: " + zero.getSpeed());
            }
        }
        helper.assertTrue(before > 88.0F && Math.abs(zero.getSpeed() - full) < 1.0E-3, "round and at his pace in 3 s: " + before + ", " + zero.getSpeed());
        float pace = zero.getSpeed();
        for (int i = 0; i < 8; i++) {
            zero.getMoveControl().tick();
            helper.assertTrue(zero.getSpeed() <= pace, "slower and slower");
            helper.assertTrue(i > 0 || zero.getSpeed() > 0.0F, "not stopped dead");
            pace = zero.getSpeed();
        }
        helper.assertTrue(pace == 0.0F && zero.zza == 0.0F, "stopped: " + pace);
        clear(helper);
        helper.succeed();
    }

    /** Someone he's not interested in he leaves be, till they come right up to him, or hurt him. */
    @GameTest(template = FLOOR, batch = "gmo_fight_leaves_alone", timeoutTicks = 40)
    public static void heLeavesBeWhatBoresHim(GameTestHelper helper) {
        clear(helper);
        GodzillaEntity one = put(helper, ModEntities.GODZILLA.get(), 0.0, 0.0F);
        one.skipIntro();
        one.setNoAi(true);
        net.minecraft.world.entity.monster.Zombie zombie = put(helper, EntityType.ZOMBIE, 70.0, 180.0F);
        zombie.setNoAi(true);
        helper.assertTrue(one.isValidTarget(zombie), "he goes for it");
        one.instincts.leaveAlone(zombie);
        helper.assertFalse(one.isValidTarget(zombie), "he's lost interest in it");
        Vec3 off = zombie.position();
        zombie.setPos(one.getX(), one.getY(), one.getZ() + 20.0);
        helper.assertTrue(one.isValidTarget(zombie), "right in front of him, it won't be left");
        zombie.setPos(off);
        one.hurt(one.damageSources().mobAttack(zombie), 1.0F);
        helper.assertTrue(one.isValidTarget(zombie), "it's had a go at him: he's after it again");
        zombie.discard();
        clear(helper);
        helper.succeed();
    }

    /** King Ghidorah right by a Godzilla charging breaks his breath off with a bite; never Minus Zero's opening one, nor once it's too late. */
    @GameTest(template = FLOOR, batch = "gmo_fight_breaks_off", timeoutTicks = 40)
    public static void kingGhidorahBreaksOffABreathHeCanReach(GameTestHelper helper) {
        clear(helper);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 24.0, 180.0F);
        Vec3 jaws = g.locator(KingGhidorahEntity.Head.MIDDLE.biteMouth);
        zero.setPos(jaws.x, g.getY(), jaws.z);
        zero.startCharging();
        helper.assertFalse(g.canBreakOff(zero), "his opening breath's waited out");
        zero.hasMet(g);
        helper.assertTrue(g.canBreakOff(zero), "any other, he goes for");
        zero.setChargeTicks(GodzillaEntity.BEAM_START_TICK - 5);
        helper.assertFalse(g.canBreakOff(zero), "too late to");
        zero.cancelBreath();
        clear(helper);
        helper.succeed();
    }

    // ------------------------------------------------------------------ every third blow

    @GameTest(template = FLOOR, batch = "gmo_fight_knocked_zero", timeoutTicks = 300)
    public static void kingGhidorahsThirdBlowDrivesMinusZeroBack(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 1, 7);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 36.0, 180.0F);
        long[] from = {-1};
        double[] was = {0.0};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!ground.ready()) {
                    return;
                }
                from[0] = helper.getTick();
                was[0] = apart(zero, g);
                g.startBite(KingGhidorahEntity.Head.MIDDLE);
                zero.hurt(g.damageSources().mobAttack(g), 5.0F);
                zero.hurt(g.damageSources().mobAttack(g), 5.0F);
                helper.assertTrue(Rivals.taken(zero) == 1 && !zero.isKnockedBack(), "one bite, however often it touches him, is one blow: " + Rivals.taken(zero));
                g.startStomp();
                zero.hurt(g.damageSources().mobAttack(g), 5.0F);
                helper.assertTrue(Rivals.taken(zero) == 2 && !zero.isKnockedBack(), "two blows, and he stands his ground");
                g.startWhip();
                zero.hurt(g.damageSources().mobAttack(g), 5.0F);
                helper.assertTrue(zero.isKnockedBack() && Rivals.taken(zero) == 0, "the third drives him back, and they count anew");
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == 30) {
                double back = apart(zero, g) - was[0];
                helper.assertTrue(back > 36.0 && back < 42.0, "driven about 40 blocks back, went " + back);
            }
            if (t > 30 && !zero.isKnockedBack()) {
                helper.assertTrue(t <= 40, "his stagger should have been over by now: " + t);
                helper.assertTrue(zero.isClosingIn(), "and he's to walk straight back at him");
                helper.assertTrue(zero.isActive() && zero.isAlive(), "on his feet");
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_fight_knocked_ghidorah", timeoutTicks = 300)
    public static void minusZerosThirdBlowDrivesKingGhidorahBack(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 1, 7);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, 36.0, 180.0F);
        long[] from = {-1};
        double[] was = {0.0};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!ground.ready()) {
                    return;
                }
                from[0] = helper.getTick();
                was[0] = apart(zero, g);
                g.startWhip();
                for (int blow = 1; blow <= 3; blow++) {
                    helper.assertFalse(g.isKnockedBack(), "not before the third blow: " + blow);
                    zero.beginAnotherBlow();
                    g.hurt(zero.damageSources().mobAttack(zero), 5.0F);
                }
                helper.assertTrue(g.isKnockedBack(), "the third should drive him back, cutting his own attack short: " + g.getAction());
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == 30) {
                double back = apart(zero, g) - was[0];
                helper.assertTrue(back > 36.0 && back < 42.0, "driven about 40 blocks back, went " + back);
            }
            if (t > 30 && !g.isKnockedBack()) {
                helper.assertTrue(t <= 40 && g.getAction() == KingGhidorahEntity.ACTION_NONE, "his stagger over, nothing left of it: " + t + ", " + g.getAction());
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /**
     * The third blow landed, neither stands about waiting: the one who struck walks straight after the other as he's
     * driven back, and he, his stagger over, straight back at him; and no beams, lift or grab till they've closed in.
     */
    private static void walkStraightAtEachOther(GameTestHelper helper, boolean zeroStrikes) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 4, 9);
        GodzillaMinusZeroEntity zero = zero(helper, zeroStrikes ? 0.0 : 60.0, zeroStrikes ? 0.0F : 180.0F);
        KingGhidorahEntity g = ghidorah(helper, zeroStrikes ? 60.0 : 0.0, zeroStrikes ? 180.0F : 0.0F);
        net.minecraft.world.entity.LivingEntity by = zeroStrikes ? zero : g;
        net.minecraft.world.entity.LivingEntity struck = zeroStrikes ? g : zero;
        long[] met = {-1};
        long[] from = {-1};
        Vec3[] was = new Vec3[2];
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (met[0] < 0) {
                if (ground.ready()) {
                    met[0] = now;
                    zero.hasMet(g);
                    // (no beams, lift or talons before it: straight to the blows)
                    set(g, "BeamCooldown", 5000, "LiftCooldown", 5000, "GrabCooldown", 5000);
                    zero.setNoAi(false);
                    g.setNoAi(false);
                }
                return;
            }
            if (from[0] < 0) {
                // (King Ghidorah's roar at him first)
                if (now - met[0] < 30 || g.getAction() != KingGhidorahEntity.ACTION_NONE && now - met[0] < 200) {
                    return;
                }
                if (zero.inScriptedAction() && now - met[0] < 300) {
                    return;     // (a swing of his under way, he'd finish it first: his tail strike takes 4 s, turning on one foot)
                }
                for (int blow = 1; blow <= 3 && !knocked(struck); blow++) {
                    if (zeroStrikes) {
                        zero.beginAnotherBlow();
                    } else {
                        // (each of these another attack of his)
                        switch (blow) {
                            case 1 -> g.startBite(KingGhidorahEntity.Head.MIDDLE);
                            case 2 -> g.startStomp();
                            default -> g.startWhip();
                        }
                    }
                    struck.hurt(by.damageSources().mobAttack(by), 5.0F);
                }
                helper.assertTrue(knocked(struck), "the third blow should have driven him back");
                from[0] = now;
                was[0] = by.position();
                return;
            }
            long t = now - from[0];
            int action = g.getAction();
            helper.assertFalse(action == KingGhidorahEntity.ACTION_BEAM || action == KingGhidorahEntity.ACTION_LIFT
                    || action == KingGhidorahEntity.ACTION_GRAB, t + " ticks on, King Ghidorah should be walking at him, not at " + action);
            if (zeroStrikes && t == 34 && was[1] == null) {
                double walked = by.position().subtract(was[0]).horizontalDistance();
                helper.assertTrue(walked > 4.0, "he who struck should be walking after him, not standing: " + walked + " blocks in " + t + " ticks; " + zero.whatHesAt());
            }
            if (t > 30 && was[1] == null && !knocked(struck)) {
                was[1] = struck.position();
                from[0] = now;          // (from the end of his stagger)
                was[0] = by.position();
            } else if (was[1] != null && t == 20) {
                double walked = struck.position().subtract(was[1]).dot(by.position().subtract(was[1]).normalize());
                helper.assertTrue(walked > 2.0, "his stagger over, he should walk straight back at him, not stand: " + walked + " blocks in 20 ticks");
                walked = by.position().subtract(was[0]).horizontalDistance();
                helper.assertTrue(walked > 2.0, "and he who struck should be walking at him too: " + walked + " blocks in 20 ticks, " + apart(zero, g)
                        + " apart; " + zero.whatHesAt());
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** What's set of {@code g}'s for a test, as if he'd been loaded with it. */
    private static void set(KingGhidorahEntity g, Object... tags) {
        CompoundTag tag = new CompoundTag();
        g.addAdditionalSaveData(tag);
        for (int i = 0; i < tags.length; i += 2) {
            tag.putInt((String) tags[i], (Integer) tags[i + 1]);
        }
        g.readAdditionalSaveData(tag);
    }

    /** Driven back 40 blocks by his third blow, Minus Zero gets to him again and hits him: his bites don't keep him off. */
    @GameTest(template = FLOOR, batch = "gmo_fight_gets_back", timeoutTicks = 900)
    public static void knockedBackMinusZeroGetsAtKingGhidorahAgain(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 4, 9);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 40.0, 180.0F);
        long[] from = {-1};
        float[] health = {0.0F};
        int[] blows = {0};
        int[] taken = {0};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    zero.hasMet(g);
                    for (int blow = 1; blow <= 3; blow++) {
                        switch (blow) {
                            case 1 -> g.startBite(KingGhidorahEntity.Head.MIDDLE);
                            case 2 -> g.startStomp();
                            default -> g.startWhip();
                        }
                        zero.hurt(g.damageSources().mobAttack(g), 5.0F);
                    }
                    helper.assertTrue(zero.isKnockedBack(), "the third should drive him back");
                    // (tooth and claw: no beams, no lift, no talons, for as long as this takes)
                    set(g, "BeamCooldown", 5000, "LiftCooldown", 5000, "GrabCooldown", 5000);
                    zero.setNoAi(false);
                    g.setNoAi(false);
                    health[0] = g.getHealth();
                }
                return;
            }
            long t = helper.getTick() - from[0];
            if (Rivals.taken(zero) > taken[0]) {
                blows[0]++;
                GodzillaMinusOne.LOGGER.info("fight: King Ghidorah's blow {} on him at {} ticks, {} blocks off", blows[0], t, apart(zero, g));
            }
            taken[0] = Rivals.taken(zero);
            helper.assertTrue(zero.isKnockedBack() || zero.getDeltaMovement().horizontalDistance() < 1.0 && zero.getDeltaMovement().y < 0.5,
                    "a blow of his shouldn't throw him back but for the third: " + zero.getDeltaMovement());
            if (g.getHealth() < health[0]) {
                GodzillaMinusOne.LOGGER.info("fight: driven back, he's hit King Ghidorah again {} ticks later, {} blocks off, after {} blows of his",
                        t, apart(zero, g), blows[0]);
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
                return;
            }
            helper.assertTrue(t < 500, "he should have got back at him by now: " + apart(zero, g) + " blocks off, King Ghidorah at " + g.getAction()
                    + ", " + blows[0] + " blows taken; " + zero.whatHesAt());
        });
    }

    /** His gravity beams at Godzilla: twice a fight, and no more. */
    @GameTest(template = FLOOR, batch = "gmo_fight_beams", timeoutTicks = 1200)
    public static void kingGhidorahFiresHisGravityBeamsAtHimTwiceAFight(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 2, 10);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 130.0, 180.0F);
        long[] from = {-1};
        long[] over = {-1};
        helper.assertTrue(com.npjt25.godzillaminusone.Config.KING_GHIDORAH_BEAMS_PER_FIGHT.get() == 2, "twice, by default");
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = now;
                    zero.hasMet(g);
                    // (he's fired them at him once already)
                    set(g, "BeamsAtGodzilla", 1, "BeamCooldown", 0, "LiftCooldown", 5000, "GrabCooldown", 5000);
                    g.setNoAi(false);
                }
                return;
            }
            boolean beams = g.getAction() == KingGhidorahEntity.ACTION_BEAM;
            if (over[0] < 0) {
                if (g.beamsAtGodzilla() == 2 && !beams) {
                    over[0] = now;
                    helper.assertFalse(g.hasBeamsFor(zero), "that was the second time: no more of them in this fight");
                    set(g, "BeamCooldown", 0);
                }
                helper.assertTrue(now - from[0] < 800, "he should have fired them a second time by now: " + apart(zero, g) + " blocks off, at " + g.getAction());
                return;
            }
            helper.assertFalse(beams, "he's had his two, " + (now - over[0]) + " ticks ago");
            if (now - over[0] == 120) {
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    private static boolean knocked(net.minecraft.world.entity.LivingEntity e) {
        return e instanceof GodzillaEntity godzilla ? godzilla.isKnockedBack() : e instanceof KingGhidorahEntity g && g.isKnockedBack();
    }

    @GameTest(template = FLOOR, batch = "gmo_fight_close_in_zero", timeoutTicks = 700)
    public static void minusZerosThirdBlowLandedTheyWalkAtEachOther(GameTestHelper helper) {
        walkStraightAtEachOther(helper, true);
    }

    @GameTest(template = FLOOR, batch = "gmo_fight_close_in_ghidorah", timeoutTicks = 700)
    public static void kingGhidorahsThirdBlowLandedTheyWalkAtEachOther(GameTestHelper helper) {
        walkStraightAtEachOther(helper, false);
    }

    // ------------------------------------------------------------------ slammed, and dropped

    @GameTest(template = FLOOR, batch = "gmo_fight_slam", timeoutTicks = 700)
    public static void slammedMinusZeroGoesDownNotUpOverKingGhidorah(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 3, 9);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 34.0, 180.0F);
        boolean[] started = {false};
        double[] letGoAt = {Double.NaN};
        double[] highest = {-1.0E9};
        int[] falling = {0};
        boolean[] down = {false};
        helper.onEachTick(() -> {
            if (!started[0]) {
                if (ground.ready()) {
                    started[0] = true;
                    g.setNoAi(false);
                    g.startGrab(zero);
                }
                return;
            }
            if (zero.getVehicle() == g) {
                zero.setNoAi(false);        // (let go, he's to fall as he does in the game)
                return;
            }
            if (!g.hasSlammed()) {
                return;
            }
            if (Double.isNaN(letGoAt[0])) {
                letGoAt[0] = zero.getY();
            }
            highest[0] = Math.max(highest[0], zero.getY());
            helper.assertTrue(highest[0] <= letGoAt[0] + 1.0, "slammed, he should only go down: let go of at " + letGoAt[0] + ", then at "
                    + highest[0] + " (King Ghidorah at " + g.getY() + ")");
            if (!down[0]) {
                falling[0]++;
                down[0] = zero.onGround();
                helper.assertTrue(falling[0] < 15, "he should be dashed straight into the ground, not sinking down to it");
                return;
            }
            if (!g.isFlying()) {
                helper.assertTrue(apart(zero, g) > 15.0, "King Ghidorah should come down clear of him, " + apart(zero, g) + " blocks off");
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** Minus Zero standing 8 blocks higher than the ground King Ghidorah flies over: he still gets above him, seizes him and slams him. */
    @GameTest(template = FLOOR, batch = "gmo_fight_grab_high", timeoutTicks = 700)
    public static void kingGhidorahGetsAboveHimToSeizeHim(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 3, 9);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 34.0, 180.0F);
        zero.setPos(zero.getX(), SKY + 8.0, zero.getZ());
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0]) {
                if (ground.ready()) {
                    started[0] = true;
                    g.setNoAi(false);
                    g.startGrab(zero);
                }
                return;
            }
            helper.assertTrue(g.isFlying() || g.hasSlammed(), "he landed again without him: " + g.flightState());
            if (g.hasSlammed()) {
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** His lift takes a third of what a heavy blow does (it was one). */
    @GameTest(template = FLOOR, batch = "gmo_fight_lift_share")
    public static void hisLiftTakesAThirdOfAHeavyBlow(GameTestHelper helper) {
        clear(helper);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 60.0, 180.0F);
        g.startLift(zero);
        float was = zero.getHealth();
        zero.hurt(g.damageSources().indirectMagic(g, g), 2.0F);
        float took = was - zero.getHealth();
        float third = zero.getMaxHealth() * Rivals.SHARE * Rivals.HEAVY / 3.0F;
        helper.assertTrue(Math.abs(took - third) < 0.5F, "it should take " + third + ", not " + took);
        g.discard();
        zero.discard();
        helper.succeed();
    }

    /** Up again after King Ghidorah brought him down, Minus One goes after him from farther off than he'd see anything (128 blocks). */
    @GameTest(template = FLOOR, batch = "gmo_fight_hunt", timeoutTicks = 700)
    public static void upAgainMinusOneHuntsKingGhidorahFromFarOff(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 1, 15);
        GodzillaEntity one = put(helper, ModEntities.GODZILLA.get(), 0.0, 0.0F);
        one.skipIntro();
        one.setWalkFloorY(Integer.MIN_VALUE);
        one.setNoAi(true);
        KingGhidorahEntity g = ghidorah(helper, 220.0, 180.0F);
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0]) {
                if (ground.ready()) {
                    started[0] = true;
                    net.minecraft.nbt.CompoundTag tag = one.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    tag.putUUID("Hunted", g.getUUID());
                    tag.putDouble("HuntedX", g.getX());
                    tag.putDouble("HuntedZ", g.getZ());
                    tag.putBoolean("NoAI", false);
                    one.load(tag);
                }
                return;
            }
            if (apart(one, g) < 190.0) {
                helper.assertTrue(one.getTarget() == g && g.getUUID().equals(one.getHunted()), "it should be King Ghidorah he's after, not " + one.getTarget());
                g.discard();
                one.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** Met for the first time, he and Minus One roar at each other: no beams, no lift, no talons. */
    @GameTest(template = FLOOR, batch = "gmo_fight_first_sight", timeoutTicks = 400)
    public static void meetingMinusOneTheyOnlyRoarAtEachOther(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 2, 2, 7);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaEntity one = put(helper, ModEntities.GODZILLA.get(), 80.0, 180.0F);
        one.skipIntro();
        one.setWalkFloorY(Integer.MIN_VALUE);
        one.setNoAi(true);
        long[] from = {-1};
        boolean[] roared = {false, false};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    set(g, "BeamCooldown", 0, "LiftCooldown", 0, "GrabCooldown", 0);
                    one.setNoAi(false);
                    g.setNoAi(false);
                    g.setTarget(one);
                }
                return;
            }
            int action = g.getAction();
            roared[0] |= action == KingGhidorahEntity.ACTION_ROAR || action == KingGhidorahEntity.ACTION_ROAR_2;
            roared[1] |= one.isRoaring();
            helper.assertTrue(action != KingGhidorahEntity.ACTION_BEAM && action != KingGhidorahEntity.ACTION_LIFT && action != KingGhidorahEntity.ACTION_GRAB,
                    "just met, he shouldn't be at him with " + action);
            if (helper.getTick() - from[0] == 160) {
                helper.assertTrue(roared[0] && roared[1], "they should have roared at each other: him " + roared[0] + ", Minus One " + roared[1]);
                g.discard();
                one.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** Not knocked down by King Ghidorah, Minus Zero's tail attacks are his ordinary tail whip, every one of them: never his tail strike. */
    @GameTest(template = FLOOR, batch = "gmo_fight_only_whips", timeoutTicks = 700)
    public static void notKnockedDownMinusZeroOnlyWhipsHisTail(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 6);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, -42.0, 0.0F);        // (behind him, where his tail reaches)
        boolean[] ready = {false};
        int[] whips = {0};
        helper.onEachTick(() -> {
            ready[0] |= ground.ready();
            if (!ready[0]) {
                return;
            }
            zero.setOnGround(true);     // (with no AI he doesn't move, so nobody tells him he's standing on it)
            helper.assertFalse(zero.isTailGlowing() || zero.isStrikeWhip(), "no tail strike: King Ghidorah hasn't had him down (after " + whips[0] + " whips)");
            if (zero.isTailWhipping()) {
                return;
            }
            if (whips[0] == 4) {
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
                return;
            }
            Rivals.forget(g);
            helper.assertFalse(zero.strikesFirst(g), "he owes him no tail strike");
            zero.attackAsHeWould(g);
            whips[0]++;
            helper.assertTrue(zero.isTailWhipping(), "King Ghidorah behind him, it should be his tail whip, whip " + whips[0]);
        });
    }

    /** Slammed down by his lift: he lies there 2 s, gets up, and the first thing he does to him is his tail strike. */
    @GameTest(template = FLOOR, batch = "gmo_fight_lift", timeoutTicks = 1000)
    public static void droppedFromTheLiftMinusZeroIsHurledDown(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 1, 6);
        KingGhidorahEntity g = ghidorah(helper, 0.0, 0.0F);
        GodzillaMinusZeroEntity zero = zero(helper, 60.0, 180.0F);
        long[] from = {-1};
        double[] floor = {0.0};
        double[] top = {0.0};
        long[] down = {-1};
        boolean[] struck = {false};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    floor[0] = zero.getY();
                    zero.hasMet(g);
                    zero.setNoAi(false);
                    g.startLift(zero);
                }
                return;
            }
            long t = helper.getTick() - from[0];
            if (t < KingGhidorahEntity.BEAM_END_AT) {
                top[0] = Math.max(top[0], zero.getY());
                return;
            }
            helper.assertTrue(top[0] - floor[0] > 20.0, "his lift should have had him high up, " + (top[0] - floor[0]) + " blocks");
            if (down[0] >= 0) {
                // (his body on the ground, not standing there: up again after 2 s)
                long lying = helper.getTick() - down[0];
                helper.assertTrue(lying > 36 || zero.isFelled(), "slammed down, he should be lying there, " + lying + " ticks on");
                if (zero.isFelled() || zero.isKnockedBack() && lying < 74) {
                    helper.assertTrue(lying <= 41 || !zero.isFelled(), "for 2 s, not " + lying + " ticks");
                    return;
                }
                helper.assertTrue(!zero.isKnockedBack(), "and on his feet again by " + lying);
                if (!struck[0]) {
                    boolean strike = zero.isTailGlowing() || zero.isStrikeWhip();
                    helper.assertTrue(strike || !zero.isCharging() && !zero.inScriptedAction(), "up again, his next attack should be his tail strike");
                    helper.assertTrue(strike || zero.strikesFirst(g), "he should be after him for it, " + apart(zero, g) + " blocks off");
                    struck[0] = strike;
                    return;
                }
                if (!g.isSevered(KingGhidorahEntity.Head.LEFT)) {
                    helper.assertTrue(zero.isTailGlowing() || zero.isStrikeWhip(), "his tail strike should have hit him from " + apart(zero, g) + " blocks");
                    return;
                }
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
                return;
            }
            if (zero.onGround() && zero.getY() < floor[0] + 3.0) {
                helper.assertTrue(zero.isFelled(), "he should come down hard, on his body");
                down[0] = helper.getTick();
                return;
            }
            helper.assertTrue(t < KingGhidorahEntity.BEAM_END_AT + 30, "hurled down, he should be on the ground by now, not "
                    + (zero.getY() - floor[0]) + " blocks up");
        });
    }

    // ------------------------------------------------------------------ bitten where he lies

    @GameTest(template = FLOOR, batch = "gmo_fight_maul", timeoutTicks = 2400)
    public static void kingGhidorahBitesHimWhereHeLiesThenHuntsOthers(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 6);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, 70.0, 180.0F);
        zero.setDownedTicks(2200);
        boolean[] started = {false};
        boolean[] mauled = {false};
        float[] health = {-1.0F};
        int[] scars = {0};
        Villager[] villager = {null};
        boolean[] hunted = {false};
        long[] done = {-1};
        long[] clear = {-1};
        helper.onEachTick(() -> {
            if (!started[0]) {
                if (!ground.ready()) {
                    return;
                }
                started[0] = true;
                zero.setHealth(1.0F);
                Rivals.forget(zero);
                g.startStomp();
                helper.assertTrue(zero.hurt(g.damageSources().mobAttack(g), 5.0F), "King Ghidorah's blow should land on Minus Zero");
                helper.assertTrue(zero.liesBeaten(), "brought down, and to get up again: " + zero.getPhase() + ", " + zero.getDefeat());
                g.setNoAi(false);
                return;
            }
            if (villager[0] == null) {
                if (g.isMauling()) {
                    mauled[0] = true;
                    helper.assertTrue(g.getTarget() == null, "at him, he goes for nobody else");
                    if (health[0] < 0.0F) {
                        health[0] = zero.getHealth();
                    }
                    helper.assertTrue(zero.getHealth() >= health[0], "his bites don't take any more of his health");
                    helper.assertTrue(zero.liesBeaten(), "he lies there through it");
                } else if (mauled[0]) {
                    // (his fill of him had: off he goes, 30 blocks clear of him, and stays that far off)
                    if (done[0] < 0) {
                        done[0] = helper.getTick();
                        scars[0] = zero.scars();
                        helper.assertTrue(scars[0] == 6, "6 bites, a scar each: " + scars[0]);
                    }
                    double off = g.clearOf(zero);
                    if (clear[0] < 0) {
                        helper.assertTrue(helper.getTick() - done[0] < 260, "he should be 30 blocks clear of Minus Zero by now, not " + off);
                        if (off >= KingGhidorahEntity.KEEP_OFF) {
                            clear[0] = helper.getTick();
                            GodzillaMinusOne.LOGGER.info("fight: his fill of him had, King Ghidorah's {} blocks clear of Minus Zero, {} from his middle, {} ticks after his last bite",
                                    off, apart(g, zero), clear[0] - done[0]);
                        }
                        return;
                    }
                    helper.assertTrue(off > KingGhidorahEntity.KEEP_OFF - 1.5, "and he stays 30 blocks clear of him, not " + off);
                    if (helper.getTick() - clear[0] > 300) {
                        villager[0] = put(helper, EntityType.VILLAGER, 84.0, 0.0F);
                    }
                }
                return;
            }
            helper.assertTrue(!zero.liesBeaten() || g.isNoAi() || g.clearOf(zero) > KingGhidorahEntity.KEEP_OFF - 1.5,
                    "after somebody else, he still keeps 30 blocks clear of him, not " + g.clearOf(zero));
            if (!hunted[0]) {
                hunted[0] = g.getTarget() == villager[0] || !villager[0].isAlive();
                helper.assertTrue(zero.liesBeaten() && !g.isMauling(), "Minus Zero left lying there: " + zero.getPhase() + ", " + zero.getDefeat()
                        + ", health " + zero.getHealth() + ", mauling " + g.isMauling() + ", King Ghidorah at " + g.getAction() + ", after " + g.getTarget()
                        + ", " + (helper.getTick() - clear[0]) + " ticks since he was clear of him, " + helper.getTick() + " in all");
                if (hunted[0]) {
                    g.setNoAi(true);
                    zero.setDownedTicks(1);     // (that's long enough: up he gets)
                }
                return;
            }
            if (zero.isActive()) {
                helper.assertTrue(zero.scars() == scars[0], "up again, his scars are still on him: " + zero.scars());
                GodzillaMinusZeroEntity loaded = ModEntities.GODZILLA_MINUS_ZERO.get().create(helper.getLevel());
                loaded.load(zero.saveWithoutId(new CompoundTag()));
                helper.assertTrue(loaded.scars() == scars[0], "and saved with him: " + loaded.scars());
                loaded.discard();
                g.discard();
                zero.discard();
                villager[0].discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** Whether King Ghidorah's at an attack of his (not a roar, up in the air for Minus Zero's breath, or biting him where he lies). */
    private static boolean attacking(KingGhidorahEntity g) {
        int a = g.getAction();
        return a >= KingGhidorahEntity.ACTION_BITE && a <= KingGhidorahEntity.ACTION_WHIP || a == KingGhidorahEntity.ACTION_GRAB;
    }

    /**
     * Struck by Minus Zero before he brought him down (as he always is, in a fight): his fill of him had, he lets him lie.
     * (Vanilla's HurtByTargetGoal had him as his target again, every tick, for as long as he lay there.)
     */
    @GameTest(template = FLOOR, batch = "gmo_fight_maul_grudge", timeoutTicks = 1600)
    public static void hisFillOfHimHadKingGhidorahLetsHimLie(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 6);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, 60.0, 180.0F);
        zero.setDownedTicks(1500);
        long[] from = {-1};
        long[] done = {-1};
        boolean[] mauled = {false};
        int[] scars = {0};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = now;
                    zero.beginAnotherBlow();
                    helper.assertTrue(g.hurt(zero.damageSources().mobAttack(zero), 5.0F), "Minus Zero's blow should land on King Ghidorah");
                    g.setNoAi(false);
                }
                return;
            }
            if (now - from[0] < 10) {
                return;
            }
            if (now - from[0] == 10) {
                helper.assertTrue(g.getTarget() == zero, "he goes for Minus Zero, who's struck him: " + g.getTarget());
                zero.setHealth(1.0F);
                Rivals.forget(zero);
                helper.assertTrue(zero.hurt(g.damageSources().mobAttack(g), 5.0F), "King Ghidorah's blow should land on Minus Zero");
                helper.assertTrue(zero.liesBeaten(), "brought down, and to get up again: " + zero.getPhase() + ", " + zero.getDefeat());
                return;
            }
            if (done[0] < 0) {
                mauled[0] |= g.isMauling();
                if (mauled[0] && !g.isMauling()) {
                    done[0] = now;
                    scars[0] = zero.scars();
                    helper.assertTrue(scars[0] == 6, "his fill of him is 6 bites, no more, no fewer: " + scars[0]);
                }
                return;
            }
            helper.assertTrue(zero.liesBeaten(), "Minus Zero lies there");
            helper.assertFalse(attacking(g), (now - done[0]) + " ticks after his last bite he's at him again where he lies: action " + g.getAction());
            helper.assertTrue(zero.scars() == scars[0], "no more bites");
            if (now - done[0] > 300) {
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** First contact: King Ghidorah holds off till Minus Zero has roared, charged and fired his breath; then he's at him. */
    @GameTest(template = FLOOR, batch = "gmo_fight_first_contact", timeoutTicks = 1500)
    public static void kingGhidorahWaitsForMinusZerosFirstBreath(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 9);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, 80.0, 180.0F);
        long[] from = {-1};
        long[] fired = {-1};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = now;
                    zero.setNoAi(false);
                    g.setNoAi(false);
                }
                return;
            }
            if (fired[0] < 0) {
                helper.assertFalse(attacking(g), (now - from[0]) + " ticks after they met, Minus Zero yet to fire, he's at him: action " + g.getAction());
                helper.assertTrue(now - from[0] < 700, "Minus Zero should have fired by now: charge " + zero.getChargeTicks());
                if (zero.getChargeTicks() >= GodzillaEntity.BEAM_START_TICK + 5) {
                    fired[0] = now;
                    zero.cancelBreath();        // (before its blast goes off up here)
                    zero.setNoAi(true);
                }
                return;
            }
            helper.assertTrue(now - fired[0] < 700, "his breath fired, King Ghidorah should have gone for him by now: action " + g.getAction()
                    + ", target " + g.getTarget());
            if (attacking(g)) {
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** His beam out, Minus Zero roars in earnest (not a roar's sound over the end of his charge, his pose held), and then he's free. */
    @GameTest(template = FLOOR, batch = "gmo_fight_roar_after", timeoutTicks = 500)
    public static void hisBreathOverMinusZeroRoarsInEarnest(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 1, 1);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        long[] from = {-1};
        long[] roared = {-1};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = now;
                    zero.startCharging();
                    zero.setChargeTicks(zero.beamEndTick() - 10);
                }
                return;
            }
            if (roared[0] < 0) {
                helper.assertTrue(now - from[0] < 20, "his beam should be out by now: " + zero.getChargeTicks());
                if (zero.isRoaring()) {
                    roared[0] = now;
                    helper.assertTrue(zero.lastRoar() >= 0, "one of his own roars, its animation and all, not its sound alone");
                }
                return;
            }
            if (!zero.isRoaring()) {
                helper.assertTrue(Math.abs(now - roared[0] - GodzillaMinusZeroEntity.ROAR_LENGTHS[zero.lastRoar()]) <= 2,
                        "the whole of it, no more: " + (now - roared[0]) + " ticks");
                helper.assertTrue(!zero.isCharging(), "and his charge is over with it");
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    /** On his way to destroy a village as Minus Zero goes down: he bites him first, and then he's off to it. */
    @GameTest(template = FLOOR, batch = "gmo_fight_maul_first", timeoutTicks = 1600)
    public static void kingGhidorahBitesHimBeforeHeMakesForAVillage(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 6);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity g = ghidorah(helper, 70.0, 180.0F);
        zero.setDownedTicks(2200);
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0]) {
                if (!ground.ready()) {
                    return;
                }
                started[0] = true;
                zero.setHealth(1.0F);
                Rivals.forget(zero);
                g.setTarget(zero);
                g.seekVillage(g.blockPosition().offset(0, 0, 400));
                g.startStomp();
                helper.assertTrue(zero.hurt(g.damageSources().mobAttack(g), 5.0F), "King Ghidorah's blow should land on Minus Zero");
                g.setNoAi(false);
                return;
            }
            if (zero.scars() < KingGhidorahEntity.MAUL_BITES) {
                helper.assertTrue(!g.isFlying(), "off to the village, with " + zero.scars() + " bites: " + g.conquestState());
            } else if (g.isFlying()) {
                helper.assertTrue(g.isConquering() && !g.isMauling(), "done with him, he makes for the village: " + g.conquestState());
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ Minus Zero up again after he's brought him down

    /**
     * Brought down by King Ghidorah and up again, Minus Zero wins: that one has no beams for him any more, and however many
     * blows he lands, never brings him down again. Another King Ghidorah's a new fight.
     */
    @GameTest(template = FLOOR, batch = "gmo_fight_round_two", timeoutTicks = 1000)
    public static void upAgainMinusZeroCannotLoseToHim(GameTestHelper helper) {
        clear(helper);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity king = ghidorah(helper, 40.0, 180.0F);
        KingGhidorahEntity other = ghidorah(helper, -90.0, 0.0F);
        zero.setDownedTicks(20);
        helper.assertTrue(!zero.winsAgainst(king) && king.hasBeamsFor(zero), "the first round: he has his beams");
        zero.setHealth(1.0F);
        Rivals.forget(zero);
        zero.hurt(king.damageSources().mobAttack(king), 5.0F);
        helper.assertTrue(zero.ghidorahDowns() == 1 && !zero.isActive(), "brought down: " + zero.getPhase());
        helper.onEachTick(() -> {
            if (!zero.isActive()) {
                return;
            }
            helper.assertTrue(zero.winsAgainst(king) && !king.hasBeamsFor(zero), "up again: no more beams from him");
            helper.assertTrue(!zero.winsAgainst(other) && other.hasBeamsFor(zero), "another one's a new fight");
            float before = zero.getHealth();
            for (int i = 0; i < 60; i++) {
                Rivals.forget(zero);
                zero.hurt(king.damageSources().mobAttack(king), 40.0F);
            }
            float left = zero.getHealth() / zero.getMaxHealth();
            helper.assertTrue(zero.isActive() && zero.getHealth() < before && left > 0.09F && left < 0.5F, "hurt, never brought down: " + left);
            zero.discard();
            king.discard();
            other.discard();
            helper.succeed();
        });
    }

    /** Up again, at half his health or less, what a blow takes of him is back 5 seconds after it, to half at most; above half, it isn't. */
    @GameTest(template = FLOOR, batch = "gmo_fight_mends", timeoutTicks = 1000)
    public static void upAgainMinusZerosWoundsMend(GameTestHelper helper) {
        clear(helper);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity king = ghidorah(helper, 40.0, 180.0F);
        float max = zero.getMaxHealth();
        // (each: his health before the blow, after it, and what it should be 5 seconds on)
        float[] from = {1.0F, 0.9F, 0.4F, 0.505F};
        float[] hurt = new float[1];
        int[] at = {0, 0};
        zero.setDownedTicks(20);
        helper.onEachTick(() -> {
            if (at[0] > 0 && !zero.isActive()) {
                return;
            }
            if (at[1] == 0) {
                if (at[0] == from.length) {
                    zero.discard();
                    king.discard();
                    helper.succeed();
                    return;
                }
                zero.setHealth(at[0] == 0 ? 1.0F : max * from[at[0]]);
                zero.setTarget(king);
                Rivals.forget(zero);
                helper.assertTrue(zero.hurt(king.damageSources().mobAttack(king), 5.0F), "his blow should land");
                hurt[0] = zero.getHealth();
                if (at[0] == 0) {
                    at[0] = 1;      // (brought down: the rest once he's up)
                    return;
                }
            }
            at[1]++;
            float was = max * from[at[0]];
            helper.assertTrue(hurt[0] < was, "the blow should take something");
            if (at[1] == GodzillaMinusZeroEntity.MENDS_AFTER - 5) {
                helper.assertTrue(zero.getHealth() == hurt[0], "nothing back yet, from " + from[at[0]] + ": " + zero.getHealth() + " of " + hurt[0]);
            } else if (at[1] == GodzillaMinusZeroEntity.MENDS_AFTER + 5) {
                float back = hurt[0] > max * 0.5F ? hurt[0] : Math.min(was, max * 0.5F);
                helper.assertTrue(Math.abs(zero.getHealth() - back) < 0.01F, "from " + from[at[0]] + ", hurt to " + hurt[0] + ", now " + zero.getHealth() + ", not " + back);
                at[0]++;
                at[1] = 0;
            }
        });
    }

    // ------------------------------------------------------------------ turning into G-Ghidorah

    /**
     * Struck down to a quarter of his health by Minus Zero, King Ghidorah flies 110 blocks back from him, facing him,
     * lands, and transforms there; Minus Zero, who could walk at him or strike him, waits where he stands till it's done.
     * And at once it's their clash: both of them charging their breaths.
     */
    @GameTest(template = FLOOR, batch = "gmo_fight_fly_back", timeoutTicks = 1100)
    public static void kingGhidorahFliesBackToTransformAndMinusZeroWaits(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 5, 5, 11);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        KingGhidorahEntity king = ghidorah(helper, 34.0, 180.0F);
        long[] from = {-1};
        long[] landed = {-1};
        long[] transforming = {-1};
        double[] was = {0.0};
        Vec3[] waits = {null};
        boolean[] flew = {false};
        double[] highest = {0.0};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (!ground.ready()) {
                    return;
                }
                from[0] = now;
                zero.hasMet(king);
                zero.setNoAi(false);
                king.setNoAi(false);
                was[0] = apart(zero, king);
                king.setHealth(king.getMaxHealth() * 0.26F);
                Rivals.forget(king);
                zero.beginAnotherBlow();
                helper.assertTrue(king.hurt(zero.damageSources().mobAttack(zero), 5.0F), "Minus Zero's blow should land on him");
                helper.assertTrue(king.gTransformStarted() && king.isTransformingToG() && king.isFlyingBackToTransform() && !king.isRetreating(),
                        "struck down to his threshold, he should fly back to transform, action " + king.getAction());
                helper.assertFalse(king.hurt(zero.damageSources().mobAttack(zero), 5.0F), "nothing hurts him from here on");
                return;
            }
            if (king.isRemoved()) {
                // done: G-Ghidorah stands there, and they're both charging
                List<GGhidorahEntity> gs = helper.getLevel().getEntitiesOfClass(GGhidorahEntity.class, king.getBoundingBox().inflate(12.0));
                helper.assertTrue(gs.size() == 1, "G-Ghidorah should be standing where he transformed, " + gs.size());
                GGhidorahEntity g = gs.get(0);
                helper.assertTrue(transforming[0] > 0 && Math.abs(now - transforming[0] - com.npjt25.godzillaminusone.Config.G_TRANSFORM_TICKS.get()) <= 3,
                        "after his whole transformation, " + (now - transforming[0]) + " ticks");
                helper.assertTrue(g.isCharging() && g.isClashing() && zero.isBreathCharging(),
                        "their clash should begin at once: G-Ghidorah's action " + g.getAction() + ", clashing " + g.isClashing()
                                + ", Minus Zero charging " + zero.isBreathCharging());
                helper.assertTrue(zero.position().distanceTo(waits[0]) < 3.0, "Minus Zero should have waited where he was, went " + zero.position().distanceTo(waits[0]));
                zero.cancelBreath();
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
                return;
            }
            helper.assertTrue(now - from[0] < 700, "he should be G-Ghidorah by now: " + king.flightState());
            if (waits[0] == null) {
                waits[0] = zero.position();
            }
            helper.assertFalse(zero.isBreathCharging() || zero.isTailWhipping(), "Minus Zero should wait for him, not go for him");
            if (king.isFlying()) {
                flew[0] = true;
                highest[0] = Math.max(highest[0], king.getY() - SKY);
                helper.assertTrue(king.isFlyingBackToTransform(), "flying back: " + king.flightState());
                return;
            }
            if (landed[0] < 0) {
                landed[0] = now;
                double back = apart(zero, king) - was[0];
                double asked = com.npjt25.godzillaminusone.Config.G_FLY_BACK_DISTANCE.get();
                helper.assertTrue(asked == 110.0 && flew[0] && highest[0] > 12.0, "(the config's default, 110) off the ground, " + highest[0] + " blocks up");
                helper.assertTrue(Math.abs(back - 110.0) < 4.0, "flown 110 blocks back from him, was " + back);
                helper.assertTrue(now - from[0] < 240, "without taking for ever over it: " + (now - from[0]) + " ticks");
            }
            if (transforming[0] < 0) {
                helper.assertTrue(now - landed[0] < 10, "down, he should start to transform at once, action " + king.getAction());
                if (king.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM) {
                    transforming[0] = now;
                    Vec3 to = zero.position().subtract(king.position()).multiply(1.0, 0.0, 1.0).normalize();
                    double facing = Vec3.directionFromRotation(0.0F, king.yBodyRot).dot(to);
                    helper.assertTrue(facing > 0.97, "facing Minus Zero as he does: " + facing);
                }
            }
        });
    }

    /** Saved as he flies back, he's loaded coming down to transform (not a King Ghidorah who never will again). */
    @GameTest(template = FLOOR, batch = "gmo_fight_fly_back_saved", timeoutTicks = 300)
    public static void savedFlyingBackHeStillTransforms(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 4, 4, 9);
        KingGhidorahEntity king = ghidorah(helper, 30.0, 180.0F);
        long[] from = {-1};
        KingGhidorahEntity[] loaded = {null};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = now;
                    king.setNoAi(false);
                    king.startGTransform();
                    helper.assertTrue(king.isFlyingBackToTransform(), "with nobody to fly back from, he backs off the way he came");
                }
                return;
            }
            if (loaded[0] == null) {
                if (now - from[0] == 30) {
                    CompoundTag tag = king.saveWithoutId(new CompoundTag());
                    king.discard();
                    loaded[0] = ModEntities.KING_GHIDORAH.get().create(helper.getLevel());
                    loaded[0].load(tag);
                    helper.getLevel().addFreshEntity(loaded[0]);
                    helper.assertTrue(loaded[0].isTransformingToG(), "loaded, he's still about to transform");
                }
                return;
            }
            helper.assertTrue(now - from[0] < 200, "he should have come down and begun to transform: " + loaded[0].flightState());
            if (loaded[0].getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM) {
                helper.assertTrue(loaded[0].onGround(), "on the ground");
                loaded[0].discard();
                ground.close();
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ over G-Ghidorah's death

    @GameTest(template = FLOOR, batch = "gmo_fight_spent", timeoutTicks = 700)
    public static void afterKillingGGhidorahHeLooksDownThenRoars(GameTestHelper helper) {
        clear(helper);
        Ground ground = new Ground(helper, 1, 5, 6);
        GodzillaMinusZeroEntity zero = zero(helper, 0.0, 0.0F);
        GGhidorahEntity g = put(helper, ModEntities.G_GHIDORAH.get(), 60.0, 180.0F);
        g.setNoAi(true);
        g.setDigs(false);
        g.setSparesTerrain(true);
        long[] from = {-1};
        long[] spent = {-1};
        long[] roared = {-1};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    zero.startCharging();
                    zero.setChargeTicks(zero.beamEndTick() - 30);
                    zero.strikeWithBeam(g);
                    helper.assertTrue(g.isDyingAtomic(), "his breath kills G-Ghidorah");
                }
                return;
            }
            long now = helper.getTick();
            if (spent[0] < 0) {
                if (zero.isSpent()) {
                    spent[0] = now;
                }
                helper.assertTrue(now - from[0] < 40, "his beam over, he should be looking down");
                return;
            }
            if (roared[0] < 0) {
                if (!zero.isSpent()) {
                    helper.assertTrue(Math.abs(now - spent[0] - GodzillaEntity.SPENT_TICKS) <= 2, "he looks down 5 s, was " + (now - spent[0]) + " ticks");
                    helper.assertTrue(zero.isRoaring() && !zero.isCharging(), "and then he roars, his charge all over");
                    roared[0] = now;
                }
                return;
            }
            if (!zero.isRoaring()) {
                helper.assertTrue(Math.abs(now - roared[0] - zero.victoryRoarTicks()) <= 3, "his third roar, whole: " + (now - roared[0]) + " ticks");
                g.discard();
                zero.discard();
                ground.close();
                helper.succeed();
            }
        });
    }
}
