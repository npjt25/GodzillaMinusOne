package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEncounter;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LightningRodSpearEntity;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Ghidorah, the one-headed wyvern (entity.GhidorahEntity): half its health (the blow stopped there, arrows and guns
 * shrugged off, forced down and pinned, healed and up again), the Lightning Rod Spear, its ritual (exactly one King
 * Ghidorah, or waiting while the id is wrong), its bite, stomp and lightning, Boss Flight Speed, and its meteor (once a
 * world).
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class GhidorahGameTests {
    private static final String FLOOR = "test_floor";

    private static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    /** Keep the chunks round {@code at} ({@code r} chunks out) ticking, and let them go at the end. */
    private static void force(GameTestHelper helper, Vec3 at, int r, boolean on) {
        int cx = BlockPos.containing(at).getX() >> 4;
        int cz = BlockPos.containing(at).getZ() >> 4;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                helper.getLevel().setChunkForced(cx + x, cz + z, on);
            }
        }
        if (on) {
            // (loaded now: else a test timed from its start could be over before what it spawns there moves)
            ChunkWaits.notTicking(helper.getLevel(), List.of(BlockPos.containing(at)));
        }
    }

    /** How high up its tests are played (the tests' own pockets are deep underground: it's 46 blocks tall). */
    private static final int SKY = 270;

    /**
     * Ghidorah, standing, facing +z, doing only what it's told (no meteor: as if the world had had it), on a stone
     * platform up in the open air over the test (24 blocks across, from 48 behind it to 48 ahead).
     */
    private static GhidorahEntity spawn(GameTestHelper helper) {
        return spawn(helper, ModEntities.GHIDORAH.get().create(helper.getLevel()));
    }

    private static GhidorahEntity spawn(GameTestHelper helper, GhidorahEntity g) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
        force(helper, Vec3.atCenterOf(base), 4, true);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-12, -1, -48), base.offset(12, -1, 48))) {
            level.setBlock(p.below(), Blocks.BEDROCK.defaultBlockState(), 2);      // (one of stone on nothing's a roof: it goes through it)
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        // (what an earlier test's ruins left there)
        java.util.Map<String, Integer> left = new java.util.TreeMap<>();
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-12, 0, -48), base.offset(12, 24, 48))) {
            net.minecraft.world.level.block.state.BlockState there = level.getBlockState(p);
            if (!there.isAir()) {
                left.merge(there.getBlock().getDescriptionId(), 1, Integer::sum);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        if (!left.isEmpty()) {
            GodzillaMinusOne.LOGGER.info("ghidorah test {}: left there by another: {}", base, left);
        }
        g.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        level.addFreshEntity(g);
        g.setScripted(true);
        g.skipEntrance();
        g.setYRot(0.0F);
        g.setYBodyRot(0.0F);
        g.setYHeadRot(0.0F);
        return g;
    }

    /** The platform gone again. */
    private static void platformGone(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-12, -2, -48), base.offset(12, -1, 48))) {
            helper.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static DamageSource blow(ServerLevel level) {
        return level.damageSources().generic();
    }

    private static void done(GameTestHelper helper, Vec3 at, int r, Entity... entities) {
        for (Entity e : entities) {
            if (e != null) {
                e.discard();
            }
        }
        platformGone(helper);
        force(helper, at, Math.max(r, 4), false);
        helper.succeed();
    }

    /**
     * The blow that takes it to half its health stops at exactly half; while it's down arrows and guns (the game's
     * projectiles, this mod's Torrid, other mods' bullets) can't hurt it, though blows still can; it's pinned
     * struggling, and a hit then doesn't start its 800 ticks again. The spear can finish it from then on (at exactly
     * half, as well as below).
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_half", timeoutTicks = 200)
    public static void ghidorahsHalfHealthStopsTheBlowAndShotsStopHurting(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        helper.runAfterDelay(3, () -> {
            float max = g.getMaxHealth();
            Arrow arrow = EntityType.ARROW.create(level);
            arrow.moveTo(at.add(0, 30, 0));
            helper.assertTrue(g.hurt(level.damageSources().arrow(arrow, null), 10.0F) && g.getHealth() < max,
                    "an arrow should hurt it before it's been brought down");
            g.hurt(blow(level), max * 3.0F);
            helper.assertTrue(g.getHealth() == max * 0.5F, "the blow across half its health should stop at exactly half, not " + g.getHealth());
            helper.assertTrue(g.isImmuneToShots(), "it should be immune to arrows and guns while it's down");
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.STRUGGLE, "brought down on the ground, it should be struggling, not " + g.phase());
            helper.assertTrue(g.atOrBelowHalf(), "brought down, at exactly half, the spear should be able to finish it");
            float half = g.getHealth();
            helper.assertTrue(!g.hurt(level.damageSources().arrow(arrow, null), 10.0F) && g.getHealth() == half, "an arrow shouldn't hurt it now");
            helper.assertTrue(!g.hurt(ModDamageTypes.source(level, ModDamageTypes.TORRID, null), 10.0F) && g.getHealth() == half,
                    "the Torrid shouldn't hurt it now");
            helper.assertTrue(!g.hurt(ModDamageTypes.source(level, ModDamageTypes.MACHINE_GUN, null), 10.0F) && g.getHealth() == half,
                    "a machine gun shouldn't hurt it now");
            Boat bullet = EntityType.BOAT.create(level);      // (another mod's bullet: something fired, neither living nor a Projectile)
            helper.assertTrue(GhidorahEntity.isShot(new DamageSource(level.damageSources().generic().typeHolder(), bullet, null)),
                    "something fired at it should count as a shot");
            helper.assertTrue(!GhidorahEntity.isShot(blow(level)) && !GhidorahEntity.isShot(level.damageSources().explosion(null, null)),
                    "blows and explosions aren't shots");
            int left = g.struggleLeft();
            helper.runAfterDelay(5, () -> {
                g.invulnerableTime = 0;
                g.hurt(blow(level), 10.0F);
                helper.assertTrue(g.getHealth() < half, "a blow should still hurt it, health " + g.getHealth());
                helper.assertTrue(g.atOrBelowHalf(), "below half, the spear should still be able to finish it");
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(g.phase() == GhidorahEntity.Phase.STRUGGLE && g.struggleLeft() < left - 5,
                            "a hit while it struggles shouldn't start its struggle again (" + g.struggleLeft() + " of " + left + " left)");
                    done(helper, at, 1, g, arrow, bullet);
                });
            });
        });
    }

    /** Brought to half up in the air, it's forced down; its 800 ticks of struggling count from when it hits the ground. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_descent", timeoutTicks = 300)
    public static void ghidorahIsForcedDownOutOfTheSky(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        g.setPos(at.x, at.y + 40.0, at.z);
        g.startFlying();
        helper.runAfterDelay(2, () -> {
            g.hurt(blow(level), g.getMaxHealth());
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.DESCENT, "brought down in the air, it should fall, not " + g.phase());
        });
        int[] landed = {-1};
        helper.onEachTick(() -> {
            if (landed[0] < 0 && g.phase() == GhidorahEntity.Phase.STRUGGLE) {
                landed[0] = (int) helper.getTick();
                helper.assertTrue(g.struggleLeft() >= GhidorahEntity.STRUGGLE_TICKS - 1,
                        "its struggle should start as it hits the ground, " + g.struggleLeft() + " left");
                helper.assertTrue(g.getY() - at.y < 2.0, "it should be down on the ground, " + (g.getY() - at.y) + " up");
                done(helper, at, 3, g);
            }
        });
    }

    /**
     * Its struggle over, it gets up with a sixth of its health back (half and a sixth, from below half), takes off, shots
     * hurt it again, and half its health stops a blow again (it's brought down again).
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_recover", timeoutTicks = 200)
    public static void ghidorahRecoversHealedAndHalfStopsABlowAgain(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 3, true);
        helper.runAfterDelay(2, () -> {
            g.hurt(blow(level), g.getMaxHealth() * 0.75F);
            g.invulnerableTime = 0;
            g.hurt(blow(level), g.getMaxHealth() * 0.2F);
            helper.assertTrue(g.getHealth() < g.getMaxHealth() * 0.5F, "it should be below half");
            g.setStruggleLeft(2);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.RECOVER, "its struggle over, it should be getting up, not " + g.phase());
            float want = g.getMaxHealth() * (0.5F + GhidorahEntity.RECOVER_HEAL);
            helper.assertTrue(Math.abs(g.getHealth() - want) < 0.01F, "it should get up at half and a sixth, " + want + ", not " + g.getHealth());
            helper.assertTrue(g.isImmuneToShots(), "getting up, it should still be down: shots shouldn't hurt it yet");
        });
        helper.runAfterDelay(8 + GhidorahEntity.RECOVER_TICKS + 2, () -> {
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.TAKEOFF, "up again, it should take off, not " + g.phase());
            helper.assertTrue(!g.isImmuneToShots(), "up again, arrows and guns should hurt it again");
            float before = g.getHealth();
            g.invulnerableTime = 0;
            Arrow arrow = EntityType.ARROW.create(level);
            arrow.moveTo(at.add(0, 30, 0));
            helper.assertTrue(g.hurt(level.damageSources().arrow(arrow, null), 10.0F) && g.getHealth() < before, "an arrow should hurt it again");
            helper.assertTrue(g.hurt(ModDamageTypes.source(level, ModDamageTypes.MACHINE_GUN, null), 10.0F) || g.getHealth() < before,
                    "a machine gun should hurt it again");
            g.invulnerableTime = 0;
            g.hurt(blow(level), g.getMaxHealth());
            helper.assertTrue(g.getHealth() == g.getMaxHealth() * 0.5F, "above half again, half should stop the blow again, " + g.getHealth());
            helper.assertTrue(g.isImmuneToShots() && g.atOrBelowHalf(), "brought down again, shots should stop and the spear should finish it");
            done(helper, at, 3, g, arrow);
        });
    }

    /**
     * The Lightning Rod Spear: at Ghidorah at full health it glances off (lightning strikes it where it hit, and it lies
     * there to be picked up); brought down (the blow stopped at exactly half its health), it executes it: dead, held,
     * its ritual's 5 to 10 strikes chosen, the first soon, the last a minute after.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_spear", timeoutTicks = 200)
    public static void lightningRodSpearExecutesGhidorahBroughtDown(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        LightningRodSpearEntity[] spears = new LightningRodSpearEntity[2];
        helper.runAfterDelay(2, () -> spears[0] = throwAt(level, g));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(g.isAlive() && g.getHealth() > g.getMaxHealth() * 0.5F && !spears[0].hasExecuted(),
                    "above half, the spear shouldn't execute it");
            helper.assertTrue(spears[0].lightningAt() != null, "lightning should have struck the spear where it hit");
            helper.assertTrue(spears[0].isAlive(), "the spear should lie there, to be picked up again");
            g.invulnerableTime = 0;
            g.hurt(blow(level), g.getMaxHealth());
            helper.assertTrue(g.getHealth() == g.getMaxHealth() * 0.5F, "brought down, it should be at exactly half, " + g.getHealth());
            spears[1] = throwAt(level, g);
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(spears[1].hasExecuted(), "brought down (at exactly half), the spear should execute it");
            helper.assertTrue(g.isDeadOrDying() && g.phase() == GhidorahEntity.Phase.DEAD, "it should be dead, its corpse lying there");
            helper.assertTrue(!g.isRemoved(), "its corpse should stay for its ritual");
            int[] t = g.ritualStrikes();
            helper.assertTrue(t.length >= 5 && t.length <= 10, t.length + " strikes: should be 5 to 10");
            helper.assertTrue(t[0] >= 20 && t[0] <= 50, "the first strike should come soon after it dies, not at " + t[0]);
            helper.assertTrue(t[t.length - 1] == GhidorahEntity.TRANSFORMATION_TICKS, "the last should be at its transformation's end, not " + t[t.length - 1]);
            for (int i = 1; i < t.length; i++) {
                helper.assertTrue(t[i] > t[i - 1], "the strikes should come one after another: " + java.util.Arrays.toString(t));
            }
            helper.assertTrue(g.strikesDone() >= 1, "the first strike should have come by now (" + g.ritualTicks() + " ticks in)");
            done(helper, at, 1, g, spears[0], spears[1]);
        });
    }

    /**
     * The Lightning Rod Spear thrown freely (as a player throws it: drawn back and let go, aimed at nothing in particular),
     * three times: into the ground, into a wall, at a cow. Each time it's thrown (out of the thrower's hand, nothing
     * refused), lightning strikes it where it lands, and it ends up lying on the ground: in the ground where it stuck;
     * out of the wall, dropped to the floor below; off the cow (hurt), on the ground. Its thrower walks over it and has
     * it back.
     */
    @GameTest(template = FLOOR, batch = "gmo_spear_anywhere", timeoutTicks = 300)
    public static void lightningRodSpearThrownAnywhereStrikesAndDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
        force(helper, Vec3.atCenterOf(base), 4, true);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-12, -1, -48), base.offset(12, -1, 48))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        // a wall straight ahead of the middle thrower
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-3, 0, 14), base.offset(3, 6, 14))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        net.minecraft.world.entity.animal.Cow cow = EntityType.COW.create(level);
        cow.moveTo(base.getX() + 8.5, base.getY(), base.getZ() + 8.5, 0.0F, 0.0F);
        cow.setNoAi(true);
        level.addFreshEntity(cow);
        net.minecraft.world.entity.player.Player[] throwers = new net.minecraft.world.entity.player.Player[3];
        LightningRodSpearEntity[] spears = new LightningRodSpearEntity[3];
        boolean[] boltSeen = new boolean[3];
        Vec3[] from = {Vec3.atBottomCenterOf(base.offset(-8, 0, 0)), Vec3.atBottomCenterOf(base.offset(0, 0, 2)),
                Vec3.atBottomCenterOf(base.offset(8, 0, 2))};
        helper.onEachTick(() -> {
            // (once the ground round them is up and running: a spear in a chunk that isn't ticking yet would hang there)
            if (spears[0] != null || !ChunkWaits.notTicking(level, List.of(base.offset(-12, 0, -4), base.offset(12, 0, -4),
                    base.offset(-12, 0, 20), base.offset(12, 0, 20))).isEmpty()) {
                return;
            }
            for (int i = 0; i < 3; i++) {
                net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
                Vec3 eye = from[i].add(0.0, player.getEyeHeight(), 0.0);
                // into the ground a few blocks ahead; level at the wall; at the cow's middle
                Vec3 aim = i == 0 ? from[i].add(0.0, 0.0, 4.0) : i == 1 ? eye.add(0.0, 0.0, 10.0) : cow.getBoundingBox().getCenter();
                Vec3 d = aim.subtract(eye);
                float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
                player.moveTo(from[i].x, from[i].y, from[i].z, yaw, pitch);
                ItemStack stack = new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                stack.releaseUsing(level, player, stack.getUseDuration() - 20);
                helper.assertTrue(player.getMainHandItem().isEmpty(), "thrown " + i + ": it should have left the thrower's hand");
                List<LightningRodSpearEntity> thrown = level.getEntitiesOfClass(LightningRodSpearEntity.class,
                        new AABB(eye, eye).inflate(3.0), e -> e.getOwner() == player);
                helper.assertTrue(thrown.size() == 1, "thrown " + i + ": one spear should be flying, found " + thrown.size());
                throwers[i] = player;
                spears[i] = thrown.get(0);
            }
        });
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                LightningRodSpearEntity spear = spears[i];
                if (spear != null && spear.lightningAt() != null && !boltSeen[i]) {
                    Vec3 struck = spear.lightningAt();
                    boltSeen[i] = !level.getEntitiesOfClass(net.minecraft.world.entity.LightningBolt.class,
                            new AABB(struck, struck).inflate(1.0)).isEmpty();
                }
            }
        });
        helper.succeedWhen(() -> {
            String[] what = {"into the ground", "into the wall", "at the cow"};
            for (int i = 0; i < 3; i++) {
                LightningRodSpearEntity spear = spears[i];
                helper.assertTrue(spear != null && spear.lightningAt() != null, what[i] + ": lightning should strike it where it lands");
                helper.assertTrue(boltSeen[i], what[i] + ": a bolt should have come down on it");
                helper.assertTrue(spear.isAlive() && spear.isLanded() && spear.getY() < base.getY() + 0.6,
                        what[i] + ": it should lie on the ground, at " + spear.position().subtract(Vec3.atLowerCornerOf(base)) + ", landed " + spear.isLanded());
            }
            helper.assertTrue(spears[0].lightningAt().distanceTo(spears[0].position()) < 0.5, "into the ground: it should stay where it stuck");
            Vec3 wall = spears[1].lightningAt().subtract(Vec3.atLowerCornerOf(base));
            helper.assertTrue(wall.z > 13.0 && wall.y > 0.8, "into the wall: it should have stuck in it, up off the floor, at " + wall);
            helper.assertTrue(spears[1].getY() < spears[1].lightningAt().y - 0.5, "into the wall: it should have dropped to the floor");
            helper.assertTrue(!cow.isAlive() || cow.getHealth() < cow.getMaxHealth(), "at the cow: it should have hurt it");
            spears[0].playerTouch(throwers[0]);
            helper.assertTrue(throwers[0].getInventory().contains(new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get())) && spears[0].isRemoved(),
                    "its thrower should have it back");
            for (Entity e : spears) {
                e.discard();
            }
            cow.discard();
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-12, -1, -48), base.offset(12, 7, 48))) {
                if (!level.getBlockState(p).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);   // (and any fire the lightning lit)
                }
            }
            force(helper, Vec3.atCenterOf(base), 4, false);
        });
    }

    private static LightningRodSpearEntity throwAt(ServerLevel level, GhidorahEntity g) {
        LightningRodSpearEntity spear = ModEntities.LIGHTNING_ROD_SPEAR.get().create(level);
        Vec3 top = g.position().add(0.0, g.getBbHeight() + 12.0, 0.0);
        spear.moveTo(top.x, top.y, top.z, 0.0F, -90.0F);
        spear.setDeltaMovement(0.0, -3.0, 0.0);
        level.addFreshEntity(spear);
        return spear;
    }

    /**
     * The spear strikes Ghidorah's side as well as its middle: thrown flat at it from the side nearest the edge of the 16
     * blocks its middle stands in (the game finds creatures by where they stand, so a spear striking the side of one
     * 24 blocks wide is looking in the next 16 over), brought down, it's executed.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_spear_side", timeoutTicks = 200)
    public static void lightningRodSpearStrikesGhidorahsSide(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        LightningRodSpearEntity[] spear = new LightningRodSpearEntity[1];
        helper.runAfterDelay(3, () -> {
            g.hurt(blow(level), g.getMaxHealth());
            helper.assertTrue(g.atOrBelowHalf(), "it should be brought down");
            double edge = Math.floor(g.getX() / 16.0) * 16.0;
            double side = g.getX() - edge < 8.0 ? -1.0 : 1.0;      // (the side whose edge of its 16 blocks is nearer)
            LightningRodSpearEntity s = ModEntities.LIGHTNING_ROD_SPEAR.get().create(level);
            // (from out to its side, level with the middle of it as it lies there: the test's world is real terrain)
            Vec3 from = new Vec3(g.getX() + side * (g.getBbWidth() / 2.0 + 18.0), g.getBoundingBox().getCenter().y, g.getZ());
            s.moveTo(from.x, from.y, from.z, side > 0 ? 90.0F : -90.0F, 0.0F);
            s.setNoGravity(true);
            s.setDeltaMovement(-side * 3.0, 0.0, 0.0);
            level.addFreshEntity(s);
            spear[0] = s;
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(spear[0].hasExecuted(), "thrown at its side, the spear should strike it and execute it");
            helper.assertTrue(g.isDeadOrDying(), "it should be dead");
            done(helper, at, 3, g, spear[0]);
        });
    }

    /**
     * Its ritual's last strike: the corpse is gone and exactly one King Ghidorah stands there, and the world remembers
     * it rose (so this corpse can raise no other). With the id set wrong, the corpse waits instead, and rises once it's
     * set right.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_ritual", timeoutTicks = 300)
    public static void ghidorahsRitualRaisesExactlyOneKingGhidorah(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        String id = Config.WYVERN_RESURRECTS_AS.get();
        UUID corpse = g.getUUID();
        helper.runAfterDelay(2, () -> {
            g.hurt(blow(level), g.getMaxHealth());
            g.invulnerableTime = 0;
            g.hurt(blow(level), 50.0F);
            helper.assertTrue(g.spearHit(g, null), "below half, it should be executed");
            Config.WYVERN_RESURRECTS_AS.set("godzillaminusone:no_such_thing");
            g.setRitualTicks(GhidorahEntity.TRANSFORMATION_TICKS - 20);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(!g.isRemoved() && g.isRitualPending(), "with the id wrong, its corpse should wait");
            helper.assertTrue(g.strikesDone() == g.ritualStrikes().length, "all its strikes should have come");
            helper.assertTrue(kings(level, at).isEmpty(), "nothing should have risen yet");
            Config.WYVERN_RESURRECTS_AS.set(id);
        });
        // the id set right, it rises at its next try (5 s): counted the moment the corpse goes
        helper.onEachTick(() -> {
            if (helper.getTick() < 62 || !g.isRemoved()) {
                return;
            }
            List<KingGhidorahEntity> kings = kings(level, at);
            helper.assertTrue(kings.size() == 1, kings.size() + " King Ghidorahs rose: should be exactly one");
            UUID raised = GhidorahEncounter.get(level.getServer()).raisedFrom(corpse);
            helper.assertTrue(kings.get(0).getUUID().equals(raised), "the world should remember what rose from it");
            done(helper, at, 1, kings.get(0));
        });
    }

    /** Brought down and executed with the spear (a test's way: below half, then the spear's hit). */
    private static void execute(GameTestHelper helper, GhidorahEntity g) {
        ServerLevel level = helper.getLevel();
        g.hurt(blow(level), g.getMaxHealth());
        g.invulnerableTime = 0;
        g.hurt(blow(level), 50.0F);
        helper.assertTrue(g.spearHit(g, null), "below half, it should be executed");
    }

    /**
     * Its corpse turning into King Ghidorah (ghidorahTransformation, and he's what rises): it says so, its strikes set
     * (the 10 its minute is made around, the last at its end), its clock the ritual's (as every client draws it); at
     * the end exactly one King Ghidorah stands where it lay, facing just as it lay (so he's drawn where its last pose
     * left him), his own self (full health, no entrance of his own: it was its minute), and the corpse is gone.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_transformation", timeoutTicks = 200)
    public static void ghidorahTurnsIntoExactlyOneKingGhidorahFacingAsItLay(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        UUID corpse = g.getUUID();
        helper.assertTrue(Config.GHIDORAH_TRANSFORMATION.get(), "ghidorahTransformation should be on by default");
        int[] removedAt = {-1};
        helper.runAfterDelay(2, () -> {
            g.setYRot(37.0F);
            g.setYBodyRot(37.0F);
            execute(helper, g);
            helper.assertTrue(g.isTransforming(), "its corpse should be turning into King Ghidorah");
            helper.assertTrue(java.util.Arrays.equals(g.ritualStrikes(), GhidorahEntity.TRANSFORMATION_STRIKES),
                    "its strikes should be its transformation's, not " + java.util.Arrays.toString(g.ritualStrikes()));
        });
        helper.runAfterDelay(22, () -> {
            float seconds = g.transformationSeconds(0.0F);
            helper.assertTrue(Math.abs(seconds - g.ritualTicks() / 20.0F) < 0.06F,
                    "its clock should be its ritual's: " + seconds + " s, " + g.ritualTicks() + " ticks in");
            helper.assertTrue(g.ritualTicks() >= 15 && g.ritualTicks() <= 25, "its ritual should be going: " + g.ritualTicks());
            // down (3 s), then lying still 10 s, nothing of it stirring; and only then does it begin
            helper.assertTrue(GhidorahEntity.LIE_STILL_TICKS == 200 && GhidorahEntity.TRANSFORMATION_BEGINS == 260, "10 s lying still");
            for (int t : new int[] {80, 150, 259}) {
                g.setRitualTicks(t);
                helper.assertTrue(g.transformationSeconds(0.0F) == 4.0F, "still lying there " + t + " ticks in, not at " + g.transformationSeconds(0.0F));
            }
            g.setRitualTicks(260);
            helper.assertTrue(g.transformationSeconds(0.0F) == 10.0F, "it should begin then, at " + g.transformationSeconds(0.0F));
            g.setRitualTicks(GhidorahEntity.TRANSFORMATION_TICKS - 10);
            helper.assertTrue(Math.abs(g.transformationSeconds(0.0F) - 59.5F) < 0.01F, "on to near its end, its clock should be there too");
        });
        KingGhidorahEntity[] risen = new KingGhidorahEntity[1];
        helper.onEachTick(() -> {
            if (helper.getTick() < 24 || !g.isRemoved()) {
                return;
            }
            if (removedAt[0] < 0) {
                // the moment it's gone (before he's done anything of his own)
                removedAt[0] = (int) helper.getTick();
                List<KingGhidorahEntity> kings = kings(level, g.position());
                helper.assertTrue(kings.size() == 1, kings.size() + " King Ghidorahs rose: should be exactly one");
                KingGhidorahEntity k = kings.get(0);
                risen[0] = k;
                k.setNoAi(true);
                helper.assertTrue(k.getUUID().equals(GhidorahEncounter.get(level.getServer()).raisedFrom(corpse)),
                        "the world should remember what rose from it");
                helper.assertTrue(net.minecraft.util.Mth.degreesDifferenceAbs(k.getYRot(), g.yBodyRot) < 0.01F
                                && net.minecraft.util.Mth.degreesDifferenceAbs(k.yBodyRot, g.yBodyRot) < 0.01F,
                        "he should face as its corpse lay (" + g.yBodyRot + "), not " + k.getYRot() + " / " + k.yBodyRot);
                helper.assertTrue(k.position().subtract(g.position()).horizontalDistance() < 0.01,
                        "he should stand where it lay, not " + k.position().distanceTo(g.position()) + " off");
                helper.assertTrue(k.getHealth() == k.getMaxHealth(), "he should be at full health, " + k.getHealth());
                helper.assertTrue(k.isConquering(), "he should be after the nearest village");
                return;
            }
            if (helper.getTick() < removedAt[0] + 5) {
                return;
            }
            KingGhidorahEntity k = risen[0];
            helper.assertTrue(k.getAction() != KingGhidorahEntity.ACTION_ENTRANCE && !k.inEntrance(),
                    "he shouldn't rise out of the ground again");
            helper.assertTrue(kings(level, g.position()).size() == 1, "still exactly one King Ghidorah");
            helper.assertTrue(level.getEntitiesOfClass(GhidorahEntity.class, new AABB(at, at).inflate(30.0)).isEmpty(),
                    "no Ghidorah should be left");
            done(helper, at, 1, k);
        });
    }

    /**
     * Its transformation saved partway (the world saved, or its chunk gone and back): loaded again, it's still turning
     * into him, from just where it was (its clock, its strikes, how many have come), and it goes on from there.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_transformation_saved", timeoutTicks = 100)
    public static void ghidorahsTransformationGoesOnFromWhereItWasSaved(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        GhidorahEntity[] copy = new GhidorahEntity[1];
        helper.runAfterDelay(2, () -> {
            // brought down and hurt below half, saved and loaded: its health as it was (not back up to half)
            g.hurt(blow(level), g.getMaxHealth());
            g.invulnerableTime = 0;
            g.hurt(blow(level), 50.0F);
            float health = g.getHealth();
            GhidorahEntity hurt = ModEntities.GHIDORAH.get().create(level);
            hurt.load(g.saveWithoutId(new CompoundTag()));
            helper.assertTrue(health < g.getMaxHealth() * 0.5F && hurt.getHealth() == health,
                    "loaded again below half, its health should be as it was (" + health + "), not " + hurt.getHealth());
            helper.assertTrue(g.spearHit(g, null), "below half, it should be executed");
        });
        helper.runAfterDelay(6, () -> {
            g.setRitualTicks(GhidorahEntity.ritualTickOf(600));
        });
        helper.runAfterDelay(8, () -> {
            int ticks = g.ritualTicks();
            CompoundTag tag = g.saveWithoutId(new CompoundTag());
            g.discard();
            GhidorahEntity c = ModEntities.GHIDORAH.get().create(level);
            c.load(tag);
            copy[0] = c;
            helper.assertTrue(c.isDeadOrDying(), "loaded again, its corpse should still be dead, not at " + c.getHealth());
            helper.assertTrue(c.isTransforming(), "loaded again, it should still be turning into him");
            helper.assertTrue(c.ritualTicks() == ticks, "its ritual should be " + ticks + " ticks in, not " + c.ritualTicks());
            helper.assertTrue(Math.abs(c.transformationSeconds(0.0F) - GhidorahEntity.transformationTime(ticks) / 20.0F) < 0.01F,
                    "its clock should be where it was: " + c.transformationSeconds(0.0F) + " s");
            helper.assertTrue(java.util.Arrays.equals(c.ritualStrikes(), GhidorahEntity.TRANSFORMATION_STRIKES),
                    "its strikes should be its transformation's");
            helper.assertTrue(c.strikesDone() == g.strikesDone() && c.strikesDone() >= 5,
                    "the strikes that came should be remembered: " + c.strikesDone() + " of " + g.strikesDone());
            level.addFreshEntity(c);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!copy[0].isRemoved() && copy[0].isTransforming(), "it should still be lying there, turning");
            helper.assertTrue(copy[0].ritualTicks() > GhidorahEntity.ritualTickOf(600), "its ritual should go on: " + copy[0].ritualTicks());
            done(helper, at, 1, copy[0]);
        });
    }

    /** With ghidorahTransformation off, its ritual is as it was: no transformation, 5 to 10 strikes at random. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_transformation_off", timeoutTicks = 4000)
    public static void withTransformationOffGhidorahsRitualIsAsItWas(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        Vec3 at = g.position();
        g.setNoAi(true);
        // (Forge saves the config file as a value is set and reads it back on a thread of its own when it changes: a
        // reload set off by another test's setting can put the old value back. So it's set, let settle half a second by
        // the clock and set again if it didn't hold, as in minusOneSetToGetUpStandsBackUpAsMinusOne; and put back so)
        long[] setAt = {-1L};
        long[] restoredAt = {-1L};
        boolean[] executed = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 2) {
                return;
            }
            if (!executed[0]) {
                if (setAt[0] < 0L || Config.GHIDORAH_TRANSFORMATION.get()) {
                    Config.GHIDORAH_TRANSFORMATION.set(false);
                    setAt[0] = System.nanoTime();
                    return;
                }
                if (System.nanoTime() - setAt[0] < 500_000_000L) {
                    return;
                }
                executed[0] = true;
                try {
                    execute(helper, g);
                } finally {
                    Config.GHIDORAH_TRANSFORMATION.set(true);
                    restoredAt[0] = System.nanoTime();
                }
                helper.assertTrue(!g.isTransforming(), "with ghidorahTransformation off, its corpse shouldn't turn into him");
                int[] t = g.ritualStrikes();
                helper.assertTrue(t.length >= 5 && t.length <= 10 && t[t.length - 1] == GhidorahEntity.RITUAL_TICKS,
                        "its ritual should be its own: " + java.util.Arrays.toString(t));
                return;
            }
            if (!Config.GHIDORAH_TRANSFORMATION.get()) {
                Config.GHIDORAH_TRANSFORMATION.set(true);
                restoredAt[0] = System.nanoTime();
                return;
            }
            if (System.nanoTime() - restoredAt[0] >= 500_000_000L) {
                done(helper, at, 1, g);
            }
        });
    }

    private static List<KingGhidorahEntity> kings(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(at, at).inflate(6.0, 10.0, 6.0));
    }

    /** Its bite hurts what's between its jaws as they close, once; not what's stepped aside of them, nor behind a wall, nor round its tail. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_bite", timeoutTicks = 100)
    public static void ghidorahBitesWhereItsJawsClose(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 3, true);
        Pig jaw = pig(level, at.add(g.local(new Vec3(0.0, 0.0, GhidorahEntity.JAW_BITE.z))));
        IronGolem tough = EntityType.IRON_GOLEM.create(level);
        Vec3 by = at.add(g.local(GhidorahEntity.JAW_BITE)).multiply(1.0, 0.0, 1.0).add(g.local(new Vec3(1.5, 0.0, 0.0)));
        tough.moveTo(by.x, at.y, by.z);
        tough.setNoAi(true);
        level.addFreshEntity(tough);
        Pig beside = pig(level, at.add(g.local(new Vec3(5.5, 0.0, GhidorahEntity.JAW_BITE.z))));
        Pig tail = pig(level, at.add(g.local(new Vec3(0.0, 0.0, -40.0))));
        helper.runAfterDelay(2, () -> helper.assertTrue(g.startBite(), "it should bite"));
        helper.runAfterDelay(2 + GhidorahEntity.BITE_TICK - 3, () ->
                helper.assertTrue(jaw.getHealth() == jaw.getMaxHealth(), "nothing should be bitten before its jaws close"));
        helper.runAfterDelay(2 + GhidorahEntity.BITE_TICK + 3, () -> {
            helper.assertTrue(!jaw.isAlive() || jaw.getHealth() < jaw.getMaxHealth(), "what's where its jaws close should be bitten");
            helper.assertTrue(tough.getMaxHealth() - tough.getHealth() > 50.0F && tough.getMaxHealth() - tough.getHealth() < 65.0F,
                    "a golem between them bitten once, for 60, not " + (tough.getMaxHealth() - tough.getHealth()));
            helper.assertTrue(beside.isAlive() && beside.getHealth() == beside.getMaxHealth(), "what's stepped aside of them shouldn't be");
            helper.assertTrue(tail.isAlive() && tail.getHealth() == tail.getMaxHealth(), "what's round its tail shouldn't be");
            done(helper, at, 3, g, jaw, tail, beside, tough);
        });
    }

    /** Its bite doesn't go through a wall; and left to itself, it walks up to what it's after and bites it where its jaws close. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_bite_wall", timeoutTicks = 500)
    public static void ghidorahsBiteStopsAtAWallAndGetsWhatItsAfter(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        Pig walled = pig(level, at.add(g.local(new Vec3(0.0, 0.0, GhidorahEntity.JAW_BITE.z))));
        BlockPos c = walled.blockPosition();
        List<BlockPos> box = BlockPos.betweenClosedStream(c.offset(-2, 0, -2), c.offset(2, 4, 2)).map(BlockPos::immutable)
                .filter(p -> Math.abs(p.getX() - c.getX()) == 2 || Math.abs(p.getZ() - c.getZ()) == 2 || p.getY() == c.getY() + 4).toList();
        box.forEach(p -> level.setBlock(p, Blocks.OBSIDIAN.defaultBlockState(), 2));
        helper.runAfterDelay(2, () -> g.startBite());
        IronGolem[] golem = {null};
        helper.runAfterDelay(2 + GhidorahEntity.BITE_TICKS + 4, () -> {
            helper.assertTrue(walled.isAlive() && walled.getHealth() == walled.getMaxHealth(), "walled in, it shouldn't be bitten");
            box.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            walled.discard();
            golem[0] = EntityType.IRON_GOLEM.create(level);
            Vec3 there = at.add(g.local(new Vec3(10.0, 0.0, 35.0)));
            golem[0].moveTo(there.x, there.y, there.z);
            golem[0].setNoAi(true);
            level.addFreshEntity(golem[0]);
            g.setScripted(false);
        });
        boolean[] bit = {false};
        helper.onEachTick(() -> {
            if (golem[0] == null || bit[0]) {
                return;
            }
            g.setTarget(golem[0]);
            if (golem[0].getHealth() < golem[0].getMaxHealth()) {
                bit[0] = true;
                helper.assertTrue(g.getAction() == GhidorahEntity.ACTION_BITE, "bitten, not " + g.getAction());
                double off = g.jaws().distanceTo(golem[0].getBoundingBox().getCenter());
                helper.assertTrue(off < 7.0, "its jaws should be on it, not " + off + " blocks off");
                done(helper, at, 4, g, golem[0]);
            }
        });
    }

    /** ghidorahBiteReach: set short, its jaws don't get to what's past it; set long, it bites from further off, and gets it. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_bite_reach", timeoutTicks = 500)
    public static void ghidorahsBiteReachesAsFarAsItsSet(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        double was = Config.GHIDORAH_BITE_REACH.get();
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        Vec3 there = at.add(g.local(new Vec3(0.0, 0.0, 38.0)));
        golem.moveTo(there.x, there.y, there.z);
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        helper.runAfterDelay(2, () -> {
            Config.GHIDORAH_BITE_REACH.set(30.0);
            g.setScripted(false);
            g.setTarget(golem);
            helper.assertTrue(g.startBite(), "it should bite");
        });
        double[] from = {0.0};
        helper.runAfterDelay(2 + GhidorahEntity.BITE_TICK + 4, () -> {
            boolean whole = golem.getHealth() == golem.getMaxHealth();
            Config.GHIDORAH_BITE_REACH.set(whole ? 45.0 : was);
            helper.assertTrue(whole, "38 blocks off, a bite that reaches 30 shouldn't get it");
            Vec3 off = g.position().add(g.local(new Vec3(0.0, 0.0, 44.0)));
            golem.moveTo(off.x, off.y, off.z);
            from[0] = 44.0;
        });
        int[] last = {GhidorahEntity.ACTION_BITE};
        helper.onEachTick(() -> {
            if (from[0] == 0.0) {
                return;
            }
            g.setTarget(golem);
            if (g.getAction() == GhidorahEntity.ACTION_BITE && last[0] != GhidorahEntity.ACTION_BITE) {
                from[0] = g.position().subtract(golem.position()).horizontalDistance();
            }
            last[0] = g.getAction();
            if (golem.getHealth() < golem.getMaxHealth()) {
                Config.GHIDORAH_BITE_REACH.set(was);
                helper.assertTrue(g.getAction() == GhidorahEntity.ACTION_BITE && from[0] > 39.0, "bitten from further off than it was: " + from[0]);
                done(helper, at, 4, g, golem);
            }
        });
    }

    /**
     * Only a player on foot is ever misjudged, ghidorahAccuracyOnFoot of its attacks at them true and no two running not;
     * one in or on anything, a villager and a golem never.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_accuracy", timeoutTicks = 100)
    public static void onlyAPlayerOnFootIsEverMisjudged(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        player.moveTo(at.x, at.y, at.z + 40.0);
        int trues = 0;
        boolean last = true;
        for (int i = 0; i < 6000; i++) {
            boolean now = g.aimsTrue(player);
            helper.assertTrue(now || last, "never two misjudged running");
            last = now;
            trues += now ? 1 : 0;
        }
        double share = trues / 60.0;
        helper.assertTrue(share > 81.0 && share < 89.0, "true at a player on foot 85% of the time, not " + share + "%");
        Pig pig = pig(level, at.add(0.0, 0.0, 44.0));
        var villager = EntityType.VILLAGER.create(level);
        villager.moveTo(at.x, at.y, at.z + 40.0);
        helper.assertTrue(player.startRiding(pig, true), "riding");
        var tank = ModEntities.TANK.get().create(level);
        for (int i = 0; i < 500; i++) {
            helper.assertTrue(g.aimsTrue(player) && g.aimsTrue(villager) && g.aimsTrue(pig) && g.aimsTrue(tank), "true at anyone riding, villagers, beasts and tanks, always");
        }
        player.stopRiding();
        helper.assertTrue(GhidorahEntity.stompShare(3.0) == 1.0F && GhidorahEntity.stompShare(6.0) < 1.0F && GhidorahEntity.stompShare(9.0) < GhidorahEntity.stompShare(6.0)
                && GhidorahEntity.stompShare(11.0) == 0.0F, "its stomp less and less with distance");
        done(helper, at, 2, g, pig);
    }

    private static Pig pig(ServerLevel level, Vec3 at) {
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(at.x, at.y, at.z);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        return pig;
    }

    /** Its stomp knocks flying and hurts what's round its right foot as it comes down; not what's far from it. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_stomp", timeoutTicks = 100)
    public static void ghidorahStompsRoundItsFoot(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 3, true);
        Vec3 foot = at.add(g.local(GhidorahEntity.STOMP_FOOT));
        IronGolem near = EntityType.IRON_GOLEM.create(level);
        near.moveTo(foot.x + 4.0, at.y, foot.z);
        near.setNoAi(true);
        level.addFreshEntity(near);
        Pig far = pig(level, foot.multiply(1.0, 0.0, 1.0).add(-14.0, at.y, 0.0));       // (out to its right: its other foot's on its left)
        helper.runAfterDelay(2, () -> helper.assertTrue(g.startStomp(), "it should stomp"));
        helper.runAfterDelay(2 + GhidorahEntity.STOMP_TICK + 2, () -> {
            helper.assertTrue(!near.isAlive() || near.getHealth() < near.getMaxHealth(), "what's by its foot should be hurt");
            helper.assertTrue(far.isAlive() && far.getHealth() == far.getMaxHealth(), "what's far from its foot shouldn't be");
            done(helper, at, 3, g, near, far);
        });
    }

    /**
     * A golem in front of its feet, short of its bite, and a villager under it: stamped on, both, and it isn't left standing
     * there. (It backed off from what was between its stomp's reach and its bite's, for good with a house behind it.)
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_underfoot", timeoutTicks = 300)
    public static void ghidorahStampsOnWhatsByItsFeet(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        golem.moveTo(at.x + 3.0, at.y, at.z + 17.0);
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        net.minecraft.world.entity.npc.Villager villager = EntityType.VILLAGER.create(level);
        villager.moveTo(at.x - 7.0, at.y, at.z - 2.0);
        villager.setNoAi(true);
        level.addFreshEntity(villager);
        // (a house behind it: no backing off)
        BlockPos.betweenClosed(BlockPos.containing(at).offset(-12, 0, -16), BlockPos.containing(at).offset(12, 9, -14))
                .forEach(p -> level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2));
        g.setScripted(false);
        helper.onEachTick(() -> {
            if (golem.isAlive()) {
                g.setTarget(golem);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!golem.isAlive() && !villager.isAlive(), "both dead: the golem " + golem.getHealth() + ", the villager "
                    + villager.getHealth() + "; it's at " + g.position().subtract(at) + ", " + g.phase() + ", action " + g.getAction());
            for (net.minecraft.world.entity.LivingEntity e : List.of(golem, villager)) {
                helper.assertTrue(e.getLastDamageSource() == null || e.getLastDamageSource().is(ModDamageTypes.STOMP), "by its foot: " + e.getLastDamageSource());
            }
            BlockPos.betweenClosed(BlockPos.containing(at).offset(-12, 0, -16), BlockPos.containing(at).offset(12, 9, -14))
                    .forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            done(helper, at, 4, g, golem, villager);
        });
    }

    /** A habit it's at (sniffing the ground, looking round) dies away as soon as it's not free for it: its head isn't down there as it bites. */
    @GameTest(template = FLOOR, batch = "gmo_habits", timeoutTicks = 20)
    public static void itsHabitsEndAsItAttacks(GameTestHelper helper) {
        com.npjt25.godzillaminusone.entity.LivingMotion m = new com.npjt25.godzillaminusone.entity.LivingMotion(1L, 0,
                new com.npjt25.godzillaminusone.entity.LivingMotion.Habit(1, 1, 90, true));
        for (int i = 0; i < 45; i++) {
            m.tick(0.0F, 0.0F, 0.0F, 0.0, true);
        }
        helper.assertTrue(m.habit(0, 1.0F) > 0.9F, "at it: " + m.habit(0, 1.0F));
        for (int i = 0; i < 9; i++) {
            m.tick(0.0F, 0.0F, 0.0F, 0.0, false);
        }
        helper.assertTrue(m.habit(0, 1.0F) == 0.0F, "still at it, attacking: " + m.habit(0, 1.0F));
        helper.succeed();
    }

    /** A wall across its way, as tall as it is: it walks through it, on its feet, and nothing's left of it where it went. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_wall", timeoutTicks = 500)
    public static void ghidorahWalksThroughBuildings(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        // (from one end of the platform to the other: what it's after has to be on the ground, or it flies after it)
        g.setPos(g.position().add(0.0, 0.0, -40.0));
        Pig pig = pig(helper.getLevel(), g.position().add(0.0, 0.0, 72.0));
        pig.setInvulnerable(true);
        g.startRoar();              // (its lightning mustn't have the wall down first: it has to walk)
        helper.onEachTick(() -> {
            if (g.getAction() == GhidorahEntity.ACTION_NONE) {
                g.setScripted(false);
            }
            helper.assertFalse(g.getAction() == GhidorahEntity.ACTION_LIGHTNING, "its lightning, not its feet");
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.GROUND, "on its feet, not " + g.phase());
            g.setTarget(pig);
        });
        g.rechargeLightning();
        throughTheWall(helper, g, 16, pig);
    }

    @GameTest(template = FLOOR, batch = "gmo_king_wall", timeoutTicks = 700)
    public static void kingGhidorahWalksThroughBuildings(GameTestHelper helper) {
        kingThroughTheWall(helper, ModEntities.KING_GHIDORAH.get());
    }

    @GameTest(template = FLOOR, batch = "gmo_g_wall", timeoutTicks = 700)
    public static void gGhidorahWalksThroughBuildings(GameTestHelper helper) {
        kingThroughTheWall(helper, ModEntities.G_GHIDORAH.get());
    }

    private static void kingThroughTheWall(GameTestHelper helper, EntityType<? extends KingGhidorahEntity> type) {
        boolean was = Config.KING_GHIDORAH_DESTROYS_STRUCTURES.get();
        Config.KING_GHIDORAH_DESTROYS_STRUCTURES.set(false);       // (his feet, not his beams)
        MobGriefing.whenOver(helper, () -> Config.KING_GHIDORAH_DESTROYS_STRUCTURES.set(was));
        GhidorahEntity stand = spawn(helper);
        Vec3 at = stand.position();
        stand.discard();
        KingGhidorahEntity king = type.create(helper.getLevel());
        king.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        king.setYBodyRot(0.0F);
        king.setYHeadRot(0.0F);
        king.setDigs(false);
        king.enterNow();
        helper.getLevel().addFreshEntity(king);
        king.walkTo(at.add(0.0, 0.0, 34.0));
        throughTheWall(helper, king, 9);
    }

    private static void throughTheWall(GameTestHelper helper, net.minecraft.world.entity.Mob g, int ahead, Entity... others) {
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        BlockPos from = BlockPos.containing(at).offset(-12, 0, ahead);
        BlockPos to = from.offset(24, 44, 2);
        BlockPos.betweenClosed(from, to).forEach(p -> level.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), 2));
        MobGriefing.whenOver(helper, () -> {
            g.discard();
            BlockPos.betweenClosed(from, to).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(g.getZ() > at.z + ahead + 12.0, "through it by now: at " + g.position().subtract(at) + ", up against it " + g.horizontalCollision);
            helper.assertTrue(level.getBlockState(from.offset(12, 1, 1)).isAir(), "the wall's gone where it went");
            // (what's fallen of it may lie about a block deep: that's a road to him, Destruction.trample)
            helper.assertTrue(g.getY() < at.y + 1.5, "on the ground, not up on it: " + (g.getY() - at.y) + " at " + g.position().subtract(at) + ", on "
                    + level.getBlockStates(g.getBoundingBox().move(0.0, -0.5, 0.0).setMaxY(g.getY() - 0.01)).filter(s -> !s.isAir())
                    .collect(java.util.stream.Collectors.groupingBy(s -> s.getBlock().getDescriptionId(), java.util.stream.Collectors.counting())));
            done(helper, Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY)), 4, java.util.stream.Stream.concat(java.util.stream.Stream.of(g), java.util.Arrays.stream(others)).toArray(Entity[]::new));
        });
    }

    /**
     * Its lightning: a ray from its mouth to the first thing in its way (a pig before a wall: the pig), an explosion
     * there that, with mobGriefing off, breaks nothing.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_lightning", timeoutTicks = 120)
    public static void ghidorahsLightningStrikesTheFirstThingInItsWay(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        Vec3 mouth = g.mouth();
        // a wall ahead of its mouth, and a pig on the way to it
        BlockPos wall = BlockPos.containing(at.add(g.local(new Vec3(0.0, 0.0, 44.0)))).atY(BlockPos.containing(at).getY());
        for (BlockPos p : BlockPos.betweenClosed(wall.offset(-3, 0, 0), wall.offset(3, 6, 0))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        Vec3 wallFace = Vec3.atCenterOf(wall.above(3));
        Vec3 dir = wallFace.subtract(mouth).normalize();
        Vec3 bare = g.lightningHit(level, mouth, dir);
        helper.assertTrue(bare.distanceTo(wallFace) < 2.5, "with nothing in the way, it should strike the wall, not " + bare);
        Pig pig = pig(level, mouth.add(wallFace.subtract(mouth).scale(0.6)).subtract(0.0, 0.5, 0.0));
        pig.setNoGravity(true);
        helper.runAfterDelay(2, () -> {
            Vec3 hit = g.lightningHit(level, mouth, wallFace.subtract(mouth).normalize());
            helper.assertTrue(hit.distanceTo(pig.position()) < 3.0, "the pig in the way should be struck first, not " + hit);
            g.setTarget(pig);
            helper.assertTrue(g.startLightning(), "it should fire");
        });
        // (mobGriefing off just round the moment it fires, and on again before anything is checked: the game's rule,
        // the tests after this one break blocks)
        helper.runAfterDelay(2 + GhidorahEntity.LIGHTNING_FIRE_TICK - 2,
                () -> level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer()));
        helper.runAfterDelay(2 + GhidorahEntity.LIGHTNING_FIRE_TICK + 3, () -> {
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
            helper.assertTrue(g.getBeamEnd().distanceTo(pig.position()) < 4.0, "its beam should end at the pig");
            helper.assertTrue(!pig.isAlive(), "the pig should be struck down");
            int stone = 0;
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-3, 0, 0), wall.offset(3, 6, 0))) {
                stone += level.getBlockState(p).is(Blocks.STONE) ? 1 : 0;
            }
            helper.assertTrue(stone == 49, "with mobGriefing off, its explosion shouldn't break anything (" + (49 - stone) + " broken)");
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-3, 0, 0), wall.offset(3, 6, 0))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
            done(helper, at, 4, g, pig);
        });
    }

    /**
     * Walking at what it's after and held up by a wall nothing breaks, with a golem by it: it goes over it, and neither its
     * lightning nor a stomp is spent on the golem.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_stuck", timeoutTicks = 500)
    public static void stuckGhidorahGoesOverWhatItCantBreak(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 5, true);
        BlockPos wall = BlockPos.containing(at.add(g.local(new Vec3(0.0, 0.0, 20.0)))).atY(BlockPos.containing(at).getY());
        BlockPos low = wall.offset(-30, 0, 0);
        BlockPos high = wall.offset(30, 45, 0);
        BlockPos.betweenClosed(low, high).forEach(p -> level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2));
        Vec3 there = at.add(g.local(new Vec3(0.0, 0.0, 55.0)));
        BlockPos under = BlockPos.containing(there).below();        // (past the platform's end)
        BlockPos.betweenClosed(under.offset(-3, 0, -3), under.offset(3, 0, 3)).forEach(p -> level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2));
        Pig pig = pig(level, there);
        pig.setNoAi(true);
        pig.setInvulnerable(true);
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        Vec3 by = at.add(g.local(new Vec3(10.5, 0.0, 12.0)));
        golem.moveTo(by.x, by.y, by.z);
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        MobGriefing.whenOver(helper, () -> {
            g.discard();
            BlockPos.betweenClosed(under.offset(-3, 0, -3), under.offset(3, 0, 3)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            BlockPos.betweenClosed(low, high).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        });
        g.rechargeLightning();
        g.setScripted(false);
        g.setTarget(pig);
        boolean[] up = {false};
        helper.onEachTick(() -> {
            g.setTarget(pig);
            up[0] |= g.phase() == GhidorahEntity.Phase.TAKEOFF;
            helper.assertTrue(up[0] || g.getAction() != GhidorahEntity.ACTION_LIGHTNING && g.getAction() != GhidorahEntity.ACTION_STOMP,
                    "held up by a wall, its attacks aren't for the golem by it: " + g.getAction());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(up[0], "it should be up and over by now: " + g.phase() + " at " + g.position().subtract(at) + ", action " + g.getAction());
            done(helper, at, 5, g, pig, golem);
        });
    }

    /**
     * Fifty villagers, chickens, cows and husks in its way: it walks straight on over them, not once stopping to stamp on
     * them, its lightning kept, and in no more than half as long again as it'd take with nobody there; its feet kill some, and whoever's between them is let be.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_crowd", timeoutTicks = 500)
    public static void ghidorahWalksOnOverACrowd(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        g.setPos(g.position().add(0.0, 0.0, -30.0));
        Vec3 at = g.position();
        List<net.minecraft.world.entity.Mob> crowd = new java.util.ArrayList<>();
        List<EntityType<? extends net.minecraft.world.entity.Mob>> kinds = List.of(EntityType.VILLAGER, EntityType.CHICKEN, EntityType.COW,
                EntityType.HUSK);     // (not zombies: by day they burn, and it's its feet alone that are to hurt them)
        for (int i = 0; i < 50; i++) {
            net.minecraft.world.entity.Mob m = kinds.get(i % 4).create(level);
            // (in rows across its way, none in the middle, between its feet)
            m.moveTo(at.x + (i % 2 == 0 ? 1 : -1) * (4.0 + i % 5), at.y, at.z + 2.0 + i * 0.6);
            m.setNoAi(true);
            level.addFreshEntity(m);
            crowd.add(m);
        }
        Pig between = pig(level, at.add(0.0, 0.0, 12.0));
        Pig pig = pig(level, at.add(0.0, 0.0, 74.0));
        pig.setInvulnerable(true);
        MobGriefing.whenOver(helper, () -> {
            g.discard();
            crowd.forEach(Entity::discard);
            between.discard();
        });
        g.rechargeLightning();
        g.setScripted(false);
        g.setTarget(pig);
        helper.onEachTick(() -> {
            g.setTarget(pig);
            if (g.getZ() < at.z + 34.0) {
                helper.assertTrue(g.phase() == GhidorahEntity.Phase.GROUND && g.getAction() != GhidorahEntity.ACTION_STOMP
                        && g.getAction() != GhidorahEntity.ACTION_LIGHTNING, "straight on, on its feet: " + g.phase() + ", action " + g.getAction());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(g.getZ() > at.z + 34.0, "over them and on by now: " + g.position().subtract(at));
            long dead = crowd.stream().filter(m -> !m.isAlive()).count();
            GodzillaMinusOne.LOGGER.info("ghidorah's crowd: {} of 50 dead, {} ticks", dead, helper.getTick());
            helper.assertTrue(dead >= 5, "its feet should have come down on some of them, not " + dead);
            helper.assertTrue(crowd.stream().allMatch(m -> m.getLastDamageSource() == null || m.getLastDamageSource().is(ModDamageTypes.STOMP)), "by its feet alone");
            helper.assertTrue(between.isAlive() && between.getHealth() == between.getMaxHealth(), "between its feet, nothing's touched it");
            done(helper, Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY)), 4, g, pig, between);
        });
    }

    /** Brought down over a street of houses: the ones it comes down on are ruins, one far off isn't, bedrock's untouched, and it's on the ground, struggling. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_crash", timeoutTicks = 300)
    public static void ghidorahCrashesThroughWhatsUnderIt(GameTestHelper helper) {
        crash(helper, true);
    }

    /** ...and with mobGriefing off, not a block of them. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_crash_no_griefing", timeoutTicks = 300)
    public static void ghidorahCrashingBreaksNothingWithoutMobGriefing(GameTestHelper helper) {
        crash(helper, false);
    }

    private static void crash(GameTestHelper helper, boolean griefing) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        BlockPos base = BlockPos.containing(at);
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        boolean was = rule.get();
        rule.set(griefing, level.getServer());
        // (three houses, two floors each: under it, and one 60 behind it, out of reach of its tail; it goes on as it falls, its neck out ahead of it)
        List<BlockPos> built = new java.util.ArrayList<>();
        for (int z : new int[] {-10, 4, -62}) {
            BlockPos.betweenClosed(base.offset(-8, 0, z), base.offset(8, 9, z + 9)).forEach(p -> {
                int dx = p.getX() - base.getX();
                int dz = p.getZ() - base.getZ() - z;
                if (Math.abs(dx) == 8 || dz == 0 || dz == 9 || p.getY() == base.getY() + 4 || p.getY() == base.getY() + 9) {
                    level.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), 2);
                    built.add(p.immutable());
                }
            });
        }
        BlockPos hard = base.offset(4, 0, 2);
        level.setBlock(hard, Blocks.BEDROCK.defaultBlockState(), 2);
        MobGriefing.whenOver(helper, () -> {
            rule.set(was, level.getServer());
            g.discard();
            built.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            level.setBlock(hard, Blocks.AIR.defaultBlockState(), 2);
        });
        g.setPos(at.x, at.y + 45.0, at.z);
        g.startFlying();
        helper.runAfterDelay(2, () -> g.hurt(blow(level), g.getMaxHealth()));
        int[] down = {-1};
        helper.onEachTick(() -> {
            if (down[0] < 0 && g.phase() == GhidorahEntity.Phase.STRUGGLE) {
                down[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(down[0] > 0 && helper.getTick() > down[0] + 40, "down by now: " + g.phase() + ", " + (g.getY() - at.y) + " up");
            long near = built.stream().filter(p -> p.getZ() > base.getZ() - 40 && level.getBlockState(p).is(Blocks.OAK_PLANKS)).count();
            long all = built.stream().filter(p -> p.getZ() > base.getZ() - 40).count();
            long far = built.stream().filter(p -> p.getZ() < base.getZ() - 40 && !level.getBlockState(p).is(Blocks.OAK_PLANKS)).count();
            GodzillaMinusOne.LOGGER.info("ghidorah's crash (griefing {}): {} of {} left near, {} gone far off, at {}", griefing, near, all, far, g.position().subtract(at));
            if (griefing) {
                helper.assertTrue(near < all / 4, "ruins where it came down, not " + near + " of " + all + " blocks left");
                helper.assertTrue(g.getY() < at.y + 1.0, "on the ground, not " + (g.getY() - at.y) + " up");
            } else {
                helper.assertTrue(near == all, "mobGriefing off: " + (all - near) + " blocks gone");
            }
            helper.assertTrue(far == 0, "the house 60 blocks off left standing, not " + far + " blocks of it gone");
            helper.assertTrue(level.getBlockState(hard).is(Blocks.BEDROCK), "bedrock's bedrock");
            done(helper, at, 4, g);
        });
    }

    /**
     * Its lightning breath: 15 to 20 s to recharge after each (its own attacks wait for it: what it's after in reach,
     * it doesn't fire again meanwhile); at a player on foot aimed true most of the time (onlyAPlayerOnFootIsEverMisjudged),
     * otherwise off to one side of them, the beam passing well clear of them.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_lightning_recharge", timeoutTicks = 200)
    public static void ghidorahsLightningRechargesAndNowAndThenMissesPlayers(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        // otherwise the ground beside them, 8 to 12 blocks off, the beam coming down past them; and the same from the air
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        Pig beside = pig(level, at.add(30.0, 0.0, 30.0));
        for (boolean flying : new boolean[] {false, true}) {
            // (from the air: its mouth high over where it stood, as it comes over on an attack pass)
            Vec3 mouth = flying ? g.position().add(0.0, 55.0, -20.0) : g.mouth();
            for (Vec3 spot : List.of(at.add(0.0, 0.0, 60.0), at.add(25.0, 0.0, 40.0), at.add(0.0, 0.0, 150.0))) {
                player.moveTo(spot.x, spot.y, spot.z);
                Vec3 middle = player.getBoundingBox().getCenter();
                helper.assertTrue(g.lightningAim(mouth, player, true).distanceTo(middle) < 1.0e-6, "aimed true, at their middle");
                int trues = 0;
                for (int i = 0; i < 400; i++) {
                    Vec3 aim = g.aimAt(mouth, player);
                    if (aim.distanceTo(middle) < 1.0e-6) {
                        trues++;
                        continue;
                    }
                    double off = aim.subtract(player.position()).horizontalDistance();
                    helper.assertTrue(Math.abs(aim.y - player.getY()) < 1.0e-6 && off >= GhidorahEntity.LIGHTNING_MISS_MIN - 1.0e-6
                            && off <= GhidorahEntity.LIGHTNING_MISS_MAX + 1.0e-6, "aimed to miss, the ground 8 to 12 blocks beside them, not " + off);
                    Vec3 line = aim.subtract(mouth).normalize();
                    Vec3 to = middle.subtract(mouth);
                    double clear = to.subtract(line.scale(to.dot(line))).length();
                    helper.assertTrue(clear >= 5.0, "aimed to miss, its beam should pass them well clear, not " + clear + " blocks off");
                }
                helper.assertTrue(trues > 300 && trues < 380, (flying ? "from the air" : "on the ground")
                        + ": true at a player 85% of the time, not " + trues / 4.0 + "%");
            }
            // at anything that isn't a player, always true
            for (int i = 0; i < 50; i++) {
                helper.assertTrue(g.aimAt(mouth, beside).distanceTo(beside.getBoundingBox().getCenter()) < 1.0e-6, "true at a pig");
            }
        }
        beside.discard();
        // its recharge, and its own attacks waiting for it
        Pig pig = pig(level, at.add(0.0, 0.0, 46.0));
        pig.setInvulnerable(true);      // (there to be after, all the while)
        g.setTarget(pig);
        helper.assertTrue(g.startLightning(), "it should fire");
        int wait = g.getLightningCooldown();
        helper.assertTrue(wait >= GhidorahEntity.LIGHTNING_RECHARGE && wait <= GhidorahEntity.LIGHTNING_RECHARGE + 100,
                "15 to 20 s to recharge, not " + wait + " ticks");
        helper.assertFalse(g.lightningReady(), "not recharged yet");
        int[] fired = {0};
        int[] action = {GhidorahEntity.ACTION_LIGHTNING};
        helper.onEachTick(() -> {
            int now = g.getAction();
            if (now == GhidorahEntity.ACTION_LIGHTNING && action[0] != GhidorahEntity.ACTION_LIGHTNING) {
                fired[0]++;
            }
            action[0] = now;
            if (helper.getTick() == GhidorahEntity.LIGHTNING_TICKS + 2) {
                // (its lightning over: let it be, what it's after in its lightning's reach)
                g.setScripted(false);
                if (pig.isAlive()) {
                    g.setTarget(pig);
                }
            }
        });
        helper.runAfterDelay(GhidorahEntity.LIGHTNING_TICKS + 120, () -> {
            helper.assertTrue(fired[0] == 0, "recharging, it shouldn't fire its lightning again (fired " + fired[0] + " times)");
            helper.assertTrue(g.getLightningCooldown() > 0 && !g.lightningReady(), "still recharging: " + g.getLightningCooldown());
            done(helper, at, 4, g, pig);
        });
    }

    /**
     * What it hunts: players, villagers and their golems, nothing else (not animals, not other mobs, not Godzilla, not a
     * player in creative); and a player who hurts it, it's after above all.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_prey", timeoutTicks = 40)
    public static void ghidorahHuntsPlayersAndVillagersAndWhoeverHitsIt(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        Pig pig = pig(level, at.add(10.0, 0.0, 30.0));
        net.minecraft.world.entity.npc.Villager villager = EntityType.VILLAGER.create(level);
        villager.moveTo(at.x - 10.0, at.y, at.z + 30.0);
        villager.setNoAi(true);
        level.addFreshEntity(villager);
        // (helper.makeMockPlayer() is in creative mode, and it leaves creative players be)
        net.minecraft.world.entity.player.Player player = survivalPlayer(helper);
        player.moveTo(at.x, at.y, at.z + 30.0);
        helper.assertTrue(GhidorahEntity.isPrey(player), "it hunts players");
        helper.assertTrue(GhidorahEntity.isPrey(villager), "it hunts villagers");
        helper.assertFalse(GhidorahEntity.isPrey(pig), "not animals");
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        helper.assertTrue(GhidorahEntity.isPrey(golem), "and the golems that guard them");
        helper.assertFalse(GhidorahEntity.isPrey(EntityType.GUARDIAN.create(level)), "not other mobs");
        com.npjt25.godzillaminusone.entity.GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
        helper.assertFalse(GhidorahEntity.isPrey(godzilla), "not Godzilla");
        net.minecraft.world.entity.player.Player creative = helper.makeMockPlayer();
        helper.assertFalse(GhidorahEntity.isPrey(creative), "not a player in creative");
        g.setTarget(villager);
        helper.assertTrue(g.hurt(level.damageSources().playerAttack(player), 2.0F), "the player's blow should land");
        helper.assertTrue(g.getTarget() == player && player.getUUID().equals(g.getFocus()), "hit by a player, it's after them now: "
                + g.getTarget() + ", focus " + g.getFocus());
        done(helper, at, 4, g, pig, villager);
    }

    /** A player in survival (helper.makeMockPlayer() makes one in creative). */
    static net.minecraft.world.entity.player.Player survivalPlayer(GameTestHelper helper) {
        return new net.minecraft.world.entity.player.Player(helper.getLevel(), BlockPos.ZERO, 0.0F,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "survival-player")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
    }

    /**
     * What it's after on the ground, it chases on foot; gone far off (or up in the air), it takes off after it.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_takes_off_after", timeoutTicks = 260)
    public static void ghidorahTakesOffAfterWhatsGoneFarOff(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 8, true);
        Pig near = pig(level, at.add(0.0, 0.0, 40.0));
        near.setInvulnerable(true);
        g.setScripted(false);
        g.setTarget(near);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.GROUND, "what it's after near and on the ground: on foot after it, not " + g.phase());
            near.moveTo(at.x, at.y, at.z + GhidorahEntity.GROUND_CHASE_RANGE + 30.0);
            g.setTarget(near);
        });
        // (it may be biting as it goes, and has to get its balance back first; a bite, a miss and a roar, no longer)
        boolean[] up = {false};
        helper.onEachTick(() -> up[0] |= helper.getTick() > 20 && (g.phase() == GhidorahEntity.Phase.TAKEOFF || g.phase() == GhidorahEntity.Phase.AIR));
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(up[0], "what it's after gone far off: up after it, not " + g.phase());
            done(helper, at, 8, g, near);
        });
    }

    /**
     * Flying after what's on the ground, it gets in front of it and comes down there, LAND_AHEAD (8 blocks) in front of
     * it, facing it, with a stomp.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_lands_ahead", timeoutTicks = 500)
    public static void ghidorahComesDownInFrontOfWhatItsAfter(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 8, true);
        Pig pig = pig(level, at.add(0.0, 0.0, 26.0));
        pig.setYRot(0.0F);
        pig.setYBodyRot(0.0F);
        pig.setInvulnerable(true);      // (there all the while: a lightning on its way over isn't what's tested)
        g.moveTo(at.x, at.y + 40.0, at.z - 60.0, 0.0F, 0.0F);
        g.startFlying();
        g.setScripted(false);
        g.setTarget(pig);
        Vec3[] spot = {null};
        boolean[] landed = {false};
        helper.onEachTick(() -> {
            if (landed[0]) {
                return;
            }
            if (g.phase() == GhidorahEntity.Phase.APPROACH) {
                spot[0] = g.aheadOf(pig);
            }
            if (g.phase() == GhidorahEntity.Phase.LANDING) {
                landed[0] = true;
                Vec3 ahead = spot[0] != null ? spot[0] : g.aheadOf(pig);
                double off = g.position().subtract(ahead).horizontalDistance();
                double fromPig = g.position().subtract(pig.position()).horizontalDistance();
                helper.assertTrue(off < 4.0, "it should come down in front of the pig (" + ahead + "), not " + off + " blocks off it");
                helper.assertTrue(fromPig > GhidorahEntity.LAND_AHEAD - 4.0 && fromPig < GhidorahEntity.LAND_AHEAD + 4.0,
                        "about 8 blocks from the pig, not " + fromPig);
                float face = Math.abs(net.minecraft.util.Mth.wrapDegrees(g.getYRot()
                        - (float) (Math.atan2(pig.getZ() - g.getZ(), pig.getX() - g.getX()) * 180.0 / Math.PI - 90.0)));
                helper.assertTrue(face < 20.0F, "facing the pig, not " + face + " degrees off");
            }
        });
        helper.runAfterDelay(470, () -> {
            helper.assertTrue(landed[0], "it should have come down by now (" + g.phase() + ")");
            done(helper, at, 8, g, pig);
        });
    }

    /** Coming down on a village: through its roofs, onto the ground, not to hang or stand on top of them. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_roofs", timeoutTicks = 500)
    public static void ghidorahComesDownThroughRoofs(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 8, true);
        BlockPos base = BlockPos.containing(at);
        // (one long roof on posts, eight up, all over where it'll come down)
        BlockPos.betweenClosed(base.offset(-12, 0, 0), base.offset(12, 8, 47)).forEach(p -> {
            if (p.getY() == base.getY() + 8 || Math.floorMod(p.getX(), 6) == 0 && Math.floorMod(p.getZ(), 6) == 0) {
                level.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
        });
        net.minecraft.world.entity.npc.Villager villager = EntityType.VILLAGER.create(level);
        villager.moveTo(at.x, at.y, at.z + 24.0, 0.0F, 0.0F);
        villager.setNoAi(true);
        villager.setInvulnerable(true);
        level.addFreshEntity(villager);
        MobGriefing.whenOver(helper, () -> {
            g.discard();
            villager.discard();
            BlockPos.betweenClosed(base.offset(-12, 0, 0), base.offset(12, 8, 47)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        });
        g.moveTo(at.x, at.y + 40.0, at.z - 60.0, 0.0F, 0.0F);
        g.startFlying();
        g.rechargeLightning();
        g.setScripted(false);
        g.setTarget(villager);
        int[] over = {0};
        helper.onEachTick(() -> {
            double up = g.getY() - at.y;
            over[0] += up > 1.5 && up < 12.0 ? 1 : 0;
            helper.assertTrue(over[0] < 100, "hanging about at the height of the roofs: " + up + ", " + g.phase());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.GROUND && g.getY() < at.y + 1.5, "down on the ground by now, not "
                    + (g.getY() - at.y) + " up, " + g.phase());
            done(helper, at, 8, g, villager);
        });
    }

    /** A Shinden flown round and round, 60 blocks out and 35 up, at 1.4 blocks a tick (its top speed's 1.6), and Ghidorah up after it at {@code maneuver}, its lightning just used. */
    private static final class Dogfight {
        final GhidorahEntity g;
        final Entity craft;
        final com.npjt25.godzillaminusone.entity.ShindenEntity plane;
        final net.minecraft.world.entity.player.Player pilot;
        final Vec3 at;
        boolean parked;

        Dogfight(GameTestHelper helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver maneuver, boolean tough) {
            this(helper, maneuver, tough, ModEntities.SHINDEN.get());
        }

        Dogfight(GameTestHelper helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver maneuver, boolean tough, EntityType<?> type) {
            this(helper, maneuver, tough, type, ModEntities.GHIDORAH.get().create(helper.getLevel()));
        }

        Dogfight(GameTestHelper helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver maneuver, boolean tough, EntityType<?> type,
                 GhidorahEntity ghidorah) {
            this.g = spawn(helper, ghidorah);
            ServerLevel level = helper.getLevel();
            this.at = this.g.position();
            force(helper, this.at, 8, true);
            this.craft = type.create(level);
            this.plane = this.craft instanceof com.npjt25.godzillaminusone.entity.ShindenEntity s ? s : null;
            this.craft.setInvulnerable(tough);
            this.craft.moveTo(this.at.x + 60.0, this.at.y + 35.0, this.at.z, 0.0F, 0.0F);
            level.addFreshEntity(this.craft);
            this.pilot = survivalPlayer(helper);
            this.pilot.setInvulnerable(true);
            this.pilot.moveTo(this.craft.position());
            helper.assertTrue(this.pilot.startRiding(this.craft, true), "a pilot aboard");
            MobGriefing.whenOver(helper, () -> {
                this.pilot.stopRiding();
                this.craft.discard();
                this.g.discard();
            });
            this.g.moveTo(this.at.x + 60.0, this.at.y + 20.0, this.at.z - 70.0, 0.0F, 0.0F);
            this.g.startFlying();
            this.g.rechargeLightning();
            this.g.setScripted(false);
            this.g.setTarget(this.pilot);
            this.g.hunt().only(maneuver);
            helper.onEachTick(() -> {
                if (this.craft.isRemoved() || this.parked) {
                    return;
                }
                double a = helper.getTick() * 1.4 / 60.0;
                Vec3 to = this.at.add(Math.cos(a) * 60.0, 35.0, Math.sin(a) * 60.0);
                if (this.craft instanceof com.npjt25.godzillaminusone.entity.EmilyEntity e) {
                    e.floated(to);      // (moved by this, not by her engines)
                }
                this.craft.moveTo(to.x, to.y, to.z, (float) Math.toDegrees(a), 0.0F);
                this.pilot.setPos(to.x, to.y + 2.0, to.z);
                this.g.setTarget(this.pilot);
            });
        }

        double off() {
            return this.g.mouth().distanceTo(this.craft.position());
        }
    }

    /** A plane in the air: it's on its tail, its jaws 10 blocks off it now and then; and it falls back before it fires. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_tail", timeoutTicks = 700)
    public static void ghidorahIsOnAPlanesTail(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.REAR_PURSUIT, true);
        double[] nearest = {1000.0};
        boolean[] fired = {false};
        helper.onEachTick(() -> {
            double off = f.off();
            nearest[0] = Math.min(nearest[0], off);
            if (helper.getTick() > 120 && !fired[0]) {
                helper.assertTrue(off < 50.0, "on its tail, not " + off + " blocks off at " + helper.getTick() + ", " + f.g.phase() + " " + f.g.getManeuver());
            }
            if (f.g.getAction() == GhidorahEntity.ACTION_LIGHTNING && !fired[0]) {
                fired[0] = true;
                helper.assertTrue(nearest[0] < 13.0, "its jaws right behind the plane at times, not " + nearest[0] + " at the nearest");
                helper.assertTrue(off > GhidorahEntity.TAIL_FIRE - 5.0, "back a bit before it fires, not " + off);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(fired[0], "its lightning by now; at the nearest " + nearest[0] + ", " + f.g.phase());
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** Its bite in the air: the plane's shaken by it as its jaws shut, and not brought down by one; its pilot isn't hurt; and it flies on all the while. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_air_bite", timeoutTicks = 380)
    public static void ghidorahBitesAPlaneInTheAir(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.REAR_PURSUIT, false);
        f.pilot.setInvulnerable(false);
        double[] slowest = {10.0};
        int[] bites = {0};
        int[] was = {0};
        helper.onEachTick(() -> {
            int a = f.g.getAction();
            bites[0] += a == GhidorahEntity.ACTION_AIR_BITE && was[0] != a ? 1 : 0;
            was[0] = a;
            if (a == GhidorahEntity.ACTION_AIR_BITE) {
                slowest[0] = Math.min(slowest[0], f.g.getDeltaMovement().horizontalDistance());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(f.plane.getWobbleDamage() > 0.0F, "bitten by now, " + bites[0] + " bites, its jaws " + f.off() + " off, " + f.g.getManeuver());
            GodzillaMinusOne.LOGGER.info("ghidorah's bite in the air: number {}, at tick {}, no slower than {}", bites[0], helper.getTick(), slowest[0]);
            helper.assertTrue(f.plane.isAlive(), "one bite doesn't bring it down");
            helper.assertTrue(f.pilot.getHealth() == f.pilot.getMaxHealth(), "it's the plane that's bitten, not its pilot");
            helper.assertTrue(slowest[0] > 0.8, "it flies on as it bites, not at " + slowest[0]);
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** An Emily's bitten too, wherever on her its jaws meet her: hurt, once, and flying on. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_emily_bite", timeoutTicks = 500)
    public static void ghidorahBitesAnEmily(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.REAR_PURSUIT, false, ModEntities.EMILY.get());
        var emily = (com.npjt25.godzillaminusone.entity.EmilyEntity) f.craft;
        float whole = emily.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(emily.getHealth() < whole, "bitten by now, its jaws " + f.off() + " off, " + f.g.getManeuver() + ", action " + f.g.getAction());
            helper.assertTrue(emily.isAlive() && emily.getHealth() > whole * 0.5F, "one bite doesn't bring her down: " + emily.getHealth() + " of " + whole);
            helper.assertTrue(f.g.getAction() == GhidorahEntity.ACTION_AIR_BITE, "by its jaws, not " + f.g.getAction());
            done(helper, f.at, 8, f.g, f.craft);
        });
    }

    /** A ridge across its way, higher than it's flying after the plane: over it, never through it. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_ridge", timeoutTicks = 700)
    public static void ghidorahFliesOverARidgeAfterAPlane(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.REAR_PURSUIT, true);
        ServerLevel level = helper.getLevel();
        BlockPos low = BlockPos.containing(f.at).offset(-76, 0, -6);
        BlockPos high = low.offset(32, 26, 12);
        BlockPos.betweenClosed(low, high).forEach(p -> level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2));
        MobGriefing.whenOver(helper, () -> BlockPos.betweenClosed(low, high).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2)));
        double[] lowest = {1000.0};
        helper.onEachTick(() -> {
            Vec3 p = f.g.position();
            if (p.x > low.getX() && p.x < high.getX() + 1 && p.z > low.getZ() && p.z < high.getZ() + 1) {
                lowest[0] = Math.min(lowest[0], p.y - high.getY() - 1.0);
            }
            helper.assertTrue(lowest[0] > 0.0, "over the ridge, not " + -lowest[0] + " into it: tick " + helper.getTick() + ", at "
                    + p.subtract(f.at) + ", going " + f.g.getDeltaMovement() + ", " + f.g.getManeuver() + ", action " + f.g.getAction());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() > 560 && lowest[0] < 1000.0, "twice round, and over it");
            GodzillaMinusOne.LOGGER.info("ghidorah over a ridge: {} blocks over it at the least", lowest[0]);
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** Up over the plane, and down on it out of the sky, faster than it flies; never into the ground. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_dive", timeoutTicks = 900)
    public static void ghidorahDivesOnAPlane(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.CLIMBING, true);
        boolean[] above = {false};
        double[] best = {1000.0, 0.0};
        helper.onEachTick(() -> {
            above[0] |= f.g.getY() > f.plane.getY() + 55.0;
            if (f.g.getManeuver() == com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.DIVING_ATTACK || f.g.getAction() == GhidorahEntity.ACTION_AIR_BITE) {
                best[0] = Math.min(best[0], f.off());
                best[1] = Math.max(best[1], f.g.getDeltaMovement().length());
            }
            helper.assertTrue(f.g.getY() > f.at.y + 2.0, "it pulls out over the ground, not at " + (f.g.getY() - f.at.y));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(above[0] && best[0] < 16.0, "down on it by now: above it " + above[0] + ", at the nearest " + best[0] + ", " + f.g.getManeuver());
            helper.assertTrue(best[1] > 1.6, "faster than a plane, diving: " + best[1]);
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** Beside its cockpit, clear of its wing, for two seconds together; and in from its side. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_beside", timeoutTicks = 700)
    public static void ghidorahFliesBesideAPlaneAndCutsIn(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.PARALLEL_FLIGHT, true);
        int[] beside = {0, 0};
        double[] cut = {1000.0};
        Vec3[] was = {null};
        helper.onEachTick(() -> {
            Vec3 p = f.plane.position();
            Vec3 way = was[0] == null ? null : p.subtract(was[0]).normalize();
            was[0] = p;
            if (way == null || way.lengthSqr() < 0.5) {
                return;
            }
            Vec3 m = f.g.mouth().subtract(p);
            double along = m.dot(way);
            double out = m.subtract(way.scale(along)).length();
            if (beside[1] == 0) {
                beside[0] = Math.abs(along) < 20.0 && out > 8.0 && out < 36.0 ? beside[0] + 1 : 0;
                if (beside[0] >= 40) {
                    beside[1] = 1;
                    f.g.hunt().only(com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.SIDE_INTERCEPTION);
                }
            } else {
                cut[0] = Math.min(cut[0], f.off());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(beside[1] == 1, "beside it for two seconds by now, not " + beside[0] + " ticks; " + f.off() + " off");
            helper.assertTrue(cut[0] < 16.0, "in at it from the side by now, not " + cut[0] + " off at the nearest");
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** Its lightning at a plane on the move, one that's to strike: ahead of it, so it's struck; and struck once. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_leads", timeoutTicks = 700)
    public static void ghidorahsLightningLeadsAPlane(GameTestHelper helper) {
        lightningAtAPlane(helper, true);
    }

    /** ...and one that isn't: by beside it all the while it blazes, not touching it. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_passes_a_plane", timeoutTicks = 700)
    public static void ghidorahsLightningGoesByAPlane(GameTestHelper helper) {
        lightningAtAPlane(helper, false);
    }

    /** 35% of its lightning at a player in a plane strikes. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_plane_odds", timeoutTicks = 100)
    public static void aThirdOrSoOfGhidorahsLightningStrikesAPlane(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        Vec3 at = g.position();
        Entity plane = ModEntities.SHINDEN.get().create(helper.getLevel());
        plane.moveTo(at.x, at.y + 30.0, at.z + 40.0);
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        helper.assertTrue(player.startRiding(plane, true), "aboard");
        int trues = 0;
        for (int i = 0; i < 6000; i++) {
            trues += g.lightningTrue(player) ? 1 : 0;
        }
        helper.assertTrue(trues > 1920 && trues < 2280, "35% of it, not " + trues / 60.0 + "%");
        player.stopRiding();
        done(helper, at, 2, g, plane);
    }

    private static void lightningAtAPlane(GameTestHelper helper, boolean strikes) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.LIGHTNING_ATTACK, false, ModEntities.SHINDEN.get(),
                new GhidorahEntity(ModEntities.GHIDORAH.get(), helper.getLevel()) {
                    @Override
                    public boolean lightningTrue(net.minecraft.world.entity.LivingEntity target) {
                        return strikes;
                    }
                });
        int[] fired = {-1};
        helper.onEachTick(() -> {
            if (fired[0] < 0 && f.g.getAction() == GhidorahEntity.ACTION_LIGHTNING) {
                fired[0] = (int) helper.getTick();
                helper.assertTrue(f.plane.getWobbleDamage() == 0.0F, "nothing's touched it before");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(fired[0] > 0, "its lightning by now, " + f.g.getManeuver() + ", " + f.g.getLightningCooldown());
            helper.assertTrue(helper.getTick() > fired[0] + GhidorahEntity.LIGHTNING_FIRE_TICK + GhidorahEntity.LIGHTNING_FIRE_TICKS, "till it's done");
            boolean struck = f.plane.isRemoved() || f.plane.isEjected() || f.plane.getWobbleDamage() > 0.0F;
            helper.assertTrue(struck == strikes, "it should " + (strikes ? "" : "not ") + "have struck it, " + f.off() + " off");
            done(helper, f.at, 8, f.g, f.plane);
        });
    }

    /** The plane gone: it doesn't stay after it, and doesn't hang in the sky; forced down, it's not hunting any more. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_disengages", timeoutTicks = 300)
    public static void ghidorahLeavesOffWhenThePlanesGone(GameTestHelper helper) {
        Dogfight f = new Dogfight(helper, com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.REAR_PURSUIT, true);
        helper.runAfterDelay(60, () -> {
            f.pilot.stopRiding();
            f.pilot.discard();
            f.plane.discard();
            f.g.setTarget(null);
            f.g.hunt().only(null);
        });
        helper.runAfterDelay(80, () -> helper.assertTrue(f.g.getDeltaMovement().horizontalDistance() > 0.4, "it flies on: " + f.g.getDeltaMovement()));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(f.g.getManeuver() == com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver.NONE, "done with it by now, not " + f.g.getManeuver());
            f.g.hurt(blow(helper.getLevel()), f.g.getMaxHealth());
            helper.assertTrue(f.g.phase() == GhidorahEntity.Phase.DESCENT, "and brought down as ever, not " + f.g.phase());
            done(helper, f.at, 8, f.g);
        });
    }

    /** A Shinden flown into it takes a fifteenth of its health, blast and explosion together; and so does a burst of its guns, about. */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_plane_hits", timeoutTicks = 60)
    public static void aPlaneTakesAFifteenthOfGhidorah(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = g.position();
        force(helper, at, 4, true);
        com.npjt25.godzillaminusone.entity.ShindenEntity plane = ModEntities.SHINDEN.get().create(level);
        plane.moveTo(at.x, at.y + 20.0, at.z - 14.0, 0.0F, 0.0F);
        net.minecraft.world.entity.player.Player pilot = survivalPlayer(helper);
        float fifteenth = g.getMaxHealth() / GhidorahEntity.PLANE_HITS;
        float before = g.getHealth();
        g.hurt(ModDamageTypes.source(level, ModDamageTypes.TORRID, plane, pilot), 400.0F);
        float guns = before - g.getHealth();
        helper.assertTrue(guns > fifteenth * 0.7F && guns < fifteenth * 1.01F, "its guns: " + guns + ", not about " + fifteenth);
        before = g.getHealth();
        com.npjt25.godzillaminusone.entity.Blasts.navalMine(level, plane.position(), plane, pilot);
        com.npjt25.godzillaminusone.entity.Blasts.impact(level, plane.position(), 12.0F, plane, pilot);
        float crash = before - g.getHealth();
        helper.assertTrue(Math.abs(crash - fifteenth) < 1.0F, "flown into it: " + crash + ", not " + fifteenth);
        done(helper, at, 4, g, plane);
    }

    /**
     * No animation of either Ghidorah turns a bone round and round (once its walk and stomp had its wing-arms' shoulders
     * at tens of thousands of degrees, whirling the wings about as it walked). (The membranes' bones aside: they're
     * stretched over the wings as they're drawn.)
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_no_whirling", timeoutTicks = 20)
    public static void noGhidorahAnimationWhirlsABone(GameTestHelper helper) {
        for (String model : new String[] {"ghidorah", "king_ghidorah"}) {
            String path = "/assets/godzillaminusone/animations/entity/" + model + ".animation.json";
            com.google.gson.JsonObject anims;
            try (java.io.InputStream in = GhidorahGameTests.class.getResourceAsStream(path)) {
                anims = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("animations");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(path, e);
            }
            for (String clip : anims.keySet()) {
                com.google.gson.JsonObject bones = anims.getAsJsonObject(clip).getAsJsonObject("bones");
                for (String bone : bones.keySet()) {
                    if (bone.contains("web") || !bones.getAsJsonObject(bone).has("rotation")) {
                        continue;
                    }
                    com.google.gson.JsonElement rot = bones.getAsJsonObject(bone).get("rotation");
                    if (!rot.isJsonObject()) {
                        continue;
                    }
                    for (java.util.Map.Entry<String, com.google.gson.JsonElement> key : rot.getAsJsonObject().entrySet()) {
                        com.google.gson.JsonElement v = key.getValue().isJsonObject() ? key.getValue().getAsJsonObject().get("post") : key.getValue();
                        if (v == null || !v.isJsonArray()) {
                            continue;
                        }
                        for (com.google.gson.JsonElement x : v.getAsJsonArray()) {
                            if (x.isJsonPrimitive() && x.getAsJsonPrimitive().isNumber()) {
                                helper.assertTrue(Math.abs(x.getAsDouble()) <= 400.0, model + " " + clip + ": " + bone + " turned " + x.getAsDouble()
                                        + " degrees at " + key.getKey());
                            }
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    /** Boss Flight Speed: twice the setting, twice as fast, at once (mid-flight). */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_speed", timeoutTicks = 100)
    public static void bossFlightSpeedTakesHoldMidFlight(GameTestHelper helper) {
        GhidorahEntity g = spawn(helper);
        Vec3 at = g.position();
        force(helper, at, 4, true);
        int was = Config.BOSS_FLIGHT_SPEED.get();
        Config.BOSS_FLIGHT_SPEED.set(100);
        g.setPos(at.x, at.y + 50.0, at.z);
        g.startFlying();
        double[] slow = {0};
        helper.runAfterDelay(4, () -> {
            slow[0] = g.getDeltaMovement().horizontalDistance();
            helper.assertTrue(Math.abs(slow[0] - GhidorahEntity.FLY_SPEED) < 0.05, "at 100% it should fly " + GhidorahEntity.FLY_SPEED
                    + " blocks a tick, not " + slow[0]);
            Config.BOSS_FLIGHT_SPEED.set(200);
        });
        helper.runAfterDelay(6, () -> {
            double fast = g.getDeltaMovement().horizontalDistance();
            Config.BOSS_FLIGHT_SPEED.set(was);
            helper.assertTrue(Math.abs(fast - 2.0 * GhidorahEntity.FLY_SPEED) < 0.1, "at 200% it should fly twice as fast at once, not " + fast);
            done(helper, at, 4, g);
        });
    }

    /**
     * Its meteor, as it was (Ghidorah's Meteor Entrance off: its own model's meteor, not GhidorahMeteor's): the
     * world's first Ghidorah comes down in it (held where it strikes, unhurt), a second doesn't; its progress is saved
     * with it; and it takes off when it's done.
     */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_meteor", timeoutTicks = 400)
    public static void ghidorahsMeteorComesOnceAWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean wasEntrance = Config.METEOR_ENTRANCE.get();
        Config.METEOR_ENTRANCE.set(false);
        // (no other Ghidorah about to claim the world's meteor first: any left over from another test goes)
        for (GhidorahEntity leftover : level.getEntities(ModEntities.GHIDORAH.get(), e -> true)) {
            leftover.discard();
        }
        GhidorahEncounter encounter = GhidorahEncounter.get(level.getServer());
        encounter.reset();
        BlockPos spot = helper.absolutePos(new BlockPos(4, floorY(helper) + 1, 4));
        force(helper, Vec3.atCenterOf(spot), 2, true);
        GhidorahEntity first = ModEntities.GHIDORAH.get().spawn(level, spot, MobSpawnType.SPAWN_EGG);
        GhidorahEntity[] second = {null};
        Vec3[] at = {first.position()};
        // (timed from its own first tick: its chunk may not be running yet, on a slow machine)
        ChunkWaits.atAge(helper, first, 3, () -> {
            at[0] = first.position();       // (where it struck: held there from its first tick)
            helper.assertTrue(first.phase() == GhidorahEntity.Phase.ENTRANCE, "the world's first should come down in its meteor, not " + first.phase()
                    + " (Ghidorah's Meteor Entrance " + (Config.METEOR_ENTRANCE.get() ? "on, and it was turned off" : "off, as it should be") + ")");
            helper.assertTrue(first.getUUID().equals(encounter.meteorBoss()), "the world should remember whose meteor it was");
            // (a second, once the first has had its meteor: whichever of two spawned together ticks first would have it)
            second[0] = ModEntities.GHIDORAH.get().spawn(level, spot.offset(0, 0, 30), MobSpawnType.SPAWN_EGG);
        });
        ChunkWaits.atAge(helper, first, 6, () -> {
            helper.assertTrue(second[0].phase() != GhidorahEntity.Phase.ENTRANCE, "a second shouldn't come in a meteor");
            second[0].discard();
            float health = first.getHealth();
            helper.assertTrue(!first.hurt(level.damageSources().generic(), 100.0F) && first.getHealth() == health,
                    "it can't be hurt in its meteor");
            first.setDeltaMovement(5.0, 5.0, 5.0);
        });
        ChunkWaits.atAge(helper, first, 60, () -> {
            helper.assertTrue(first.position().distanceTo(at[0]) < 0.001, "it should be held where it strikes, " + first.position().distanceTo(at[0]) + " off");
            CompoundTag saved = first.saveWithoutId(new CompoundTag());
            GhidorahEntity copy = ModEntities.GHIDORAH.get().create(level);
            copy.load(saved);
            helper.assertTrue(copy.phase() == GhidorahEntity.Phase.ENTRANCE && Math.abs(copy.phaseTicks() - first.phaseTicks()) <= 1,
                    "its entrance's progress should be saved with it");
        });
        ChunkWaits.atAge(helper, first, GhidorahEntity.ENTRANCE_TICKS + 10, () -> {
            Config.METEOR_ENTRANCE.set(wasEntrance);
            helper.assertTrue(first.phase() == GhidorahEntity.Phase.TAKEOFF || first.phase() == GhidorahEntity.Phase.AIR,
                    "its entrance over, it should take off, not " + first.phase());
            done(helper, Vec3.atCenterOf(spot), 2, first);
        });
    }
}
