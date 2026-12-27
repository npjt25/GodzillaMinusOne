package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.RivalSceneController;
import com.npjt25.godzillaminusone.entity.RivalSceneScript;
import com.npjt25.godzillaminusone.entity.RivalSceneScript.Kind;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Godzilla Minus Zero's two scenes with King Ghidorah: their first meeting begins by itself, once, and leaves them both whole and
 * fighting; the end of round one takes him to 5 % and down, for his whole minute; and either of them broken off lets them both go.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class RivalSceneGameTests {
    private static final String FLOOR = "test_floor";
    private static final int SKY = 250;

    /** The two of them on a floor of bedrock high over the test, {@code apart} from each other. */
    private static final class Stage {
        final GameTestHelper helper;
        final ServerLevel level;
        final List<BlockPos> spots = new ArrayList<>();
        final double apart;
        GodzillaMinusZeroEntity zero;
        KingGhidorahEntity king;
        long from = -1;

        Stage(GameTestHelper helper, int behind, int ahead, double apart) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.apart = apart;
            BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
            for (int x = -4; x <= 4; x++) {
                for (int z = -behind; z <= ahead; z++) {
                    int cx = (base.getX() >> 4) + x;
                    int cz = (base.getZ() >> 4) + z;
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, SKY, cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            for (Entity e : this.level.getEntitiesOfClass(Entity.class, new AABB(base).inflate(700.0), e -> e instanceof KingGhidorahEntity || e instanceof GodzillaEntity)) {
                e.discard();
            }
            lay(Blocks.BEDROCK);
        }

        private void lay(Block block) {
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, -1, -8), p.offset(7, -1, 7))) {
                    this.level.setBlock(at, block.defaultBlockState(), 2);
                }
            }
        }

        /** Who he meets: King Ghidorah, or him turned into G-Ghidorah. */
        private EntityType<? extends KingGhidorahEntity> who = ModEntities.KING_GHIDORAH.get();

        private <T extends Entity> T put(EntityType<T> type, double ahead, float yaw) {
            T e = type.create(this.level);
            Vec3 at = this.helper.absoluteVec(new Vec3(4.5, 0.0, 4.5 + ahead));
            e.moveTo(at.x, SKY, at.z, yaw, 0.0F);
            e.setYBodyRot(yaw);
            e.setYHeadRot(yaw);
            return e;
        }

        /** Ticks since they were put there; under 0: they aren't yet. */
        long since() {
            if (this.from < 0) {
                if (!ChunkWaits.notTicking(this.level, this.spots).isEmpty()) {
                    return -1;
                }
                this.zero = put(ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0, 0.0F);
                this.zero.skipIntro();
                this.zero.addTag(RivalSceneController.WANTED);
                this.king = put(this.who, this.apart, 180.0F);
                this.king.setDigs(false);
                this.level.addFreshEntity(this.zero);
                this.level.addFreshEntity(this.king);
                this.from = this.helper.getTick();
            }
            return this.helper.getTick() - this.from;
        }

        RivalSceneController now() {
            return RivalSceneController.of(this.zero);
        }

        void letGo(String when) {
            this.helper.assertTrue(now() == null && RivalSceneController.of(this.king) == null && !this.zero.scene().on() && !this.king.scene().on(), when + ", they should both be out of it");
        }

        void close() {
            this.zero.discard();
            this.king.discard();
            lay(Blocks.AIR);
            Destruction.stopBlasts(this.level);
            ChunkWaits.release(this.level, this.helper.absolutePos(BlockPos.ZERO), this.spots);
            this.helper.succeed();
        }
    }

    @GameTest(template = FLOOR, batch = "gmo_rivals_meet", timeoutTicks = 2200)
    public static void theirFirstMeetingBeginsByItselfOnce(GameTestHelper helper) {
        Stage it = new Stage(helper, 4, 10, 122.0);
        RivalSceneController[] first = {null};
        long[] over = {-1};
        Vec3[] left = new Vec3[2];
        double[] most = {0.0};
        helper.onEachTick(() -> {
            long t = it.since();
            if (t < 0) {
                return;
            }
            RivalSceneController now = it.now();
            if (first[0] == null) {
                first[0] = now;
                helper.assertTrue(now != null || t < 100, "they've seen each other: it should have begun");
                return;
            }
            if (over[0] < 0) {
                if (now != null) {
                    helper.assertTrue(now == first[0] && now.kind() == Kind.FIRST_CONTACT, "it's the one scene");
                    if (now.scene() != null) {
                        most[0] = Math.max(most[0], it.zero.position().distanceTo(now.scene().place(now.n(), false)) + it.king.position().distanceTo(now.scene().place(now.n(), true)));
                    }
                    return;
                }
                helper.assertTrue(first[0].why().equals("done") && first[0].n() >= RivalSceneScript.of(Kind.FIRST_CONTACT).length, "it's gone right through: " + first[0].why() + " at " + first[0].n());
                helper.assertTrue(most[0] < 3.0, "they were where the scene had them, " + most[0] + " off at most");
                it.letGo("it's over");
                helper.assertTrue(it.king.getHealth() >= it.king.getMaxHealth() && it.zero.getHealth() >= it.zero.getMaxHealth(), "nobody's hurt by it");
                helper.assertTrue(it.zero.getTarget() == it.king && it.king.getTarget() == it.zero, "and it's each other they're after");
                over[0] = t;
                left[0] = it.zero.position();
                left[1] = it.king.position();
                return;
            }
            helper.assertTrue(now == null || now.kind() != Kind.FIRST_CONTACT, "never twice for the two of them");
            if (t - over[0] > 60 && (it.zero.position().distanceTo(left[0]) > 3.0 || it.king.position().distanceTo(left[1]) > 3.0)) {
                it.close();
                return;
            }
            helper.assertTrue(t - over[0] < 500, "they should have gone for each other by now");
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_rivals_broken_off", timeoutTicks = 900)
    public static void brokenOffItLetsThemGo(GameTestHelper helper) {
        Stage it = new Stage(helper, 4, 10, 122.0);
        RivalSceneController[] first = {null};
        long[] over = {-1};
        helper.onEachTick(() -> {
            long t = it.since();
            if (t < 0) {
                return;
            }
            if (first[0] == null) {
                first[0] = it.now();
                helper.assertTrue(first[0] != null || t < 100, "it should have begun");
                return;
            }
            if (over[0] < 0) {
                helper.assertTrue(!first[0].isOver(), "over too soon: " + first[0].why());
                if (first[0].n() >= 300.0) {
                    first[0].stop("told to");
                    over[0] = t;
                    it.letGo("broken off");
                    helper.assertTrue(it.zero.isActive() && it.king.isAlive() && !it.king.isInvulnerable(), "up and about, both of them");
                }
                return;
            }
            it.letGo("broken off");
            if (t - over[0] == 5) {
                float had = it.king.getHealth();
                it.king.hurt(helper.getLevel().damageSources().mobAttack(it.zero), 40.0F);
                helper.assertTrue(it.king.getHealth() < had, "he can be hurt again");
            }
            if (t - over[0] > 60) {
                it.close();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_rivals_off", timeoutTicks = 400)
    public static void turnedOffItNeverBegins(GameTestHelper helper) {
        Stage it = new Stage(helper, 4, 10, 122.0);
        Config.FIRST_CONTACT.set(false);
        helper.onEachTick(() -> {
            long t = it.since();
            boolean none = t < 0 || it.now() == null;
            if (!none || t > 60) {
                Config.FIRST_CONTACT.set(true);
            }
            helper.assertTrue(none, "it's turned off");
            if (t > 60) {
                it.close();
            }
        });
    }

    /** King Ghidorah, turned into G-Ghidorah, is no one new to Minus Zero: they don't meet for the first time all over again. */
    @GameTest(template = FLOOR, batch = "gmo_rivals_g_ghidorah", timeoutTicks = 400)
    public static void gGhidorahIsNobodyNewToMeet(GameTestHelper helper) {
        Stage it = new Stage(helper, 4, 10, 122.0);
        it.who = ModEntities.G_GHIDORAH.get();
        helper.onEachTick(() -> {
            long t = it.since();
            helper.assertTrue(t < 0 || it.now() == null, "he's met him before, as King Ghidorah");
            if (t > 120) {
                it.close();
            }
        });
    }

    /** Told quicker in the middle, it goes through every tick of the script in order, none twice, and is over sooner. */
    @GameTest(template = FLOOR, batch = "gmo_rivals_pace", timeoutTicks = 20)
    public static void theFirstMeetingsPaceNeverRunsBack(GameTestHelper helper) {
        int length = RivalSceneScript.of(Kind.FIRST_CONTACT).length;
        for (int n = 0; n <= length; n++) {
            double when = RivalSceneScript.when(Kind.FIRST_CONTACT, n);
            double next = RivalSceneScript.when(Kind.FIRST_CONTACT, n + 1) - when;
            helper.assertTrue(next > 0.49 && next < 1.01, "the script's tick " + n + " takes " + next + " of the game's");
            helper.assertTrue(Math.abs(RivalSceneScript.tick(Kind.FIRST_CONTACT, when) - n) < 1.0E-6, "there and back: " + n);
        }
        double all = RivalSceneScript.when(Kind.FIRST_CONTACT, length);
        helper.assertTrue(all > 840.0 && all < 855.0, "42.4 seconds of it: " + all + " ticks");
        helper.assertTrue(RivalSceneScript.tick(Kind.ROUND_ONE, 300.0) == 300.0, "round one's end is as it's laid out");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_rivals_round_one", timeoutTicks = 1500)
    public static void theEndOfRoundOneBringsHimDownForHisMinute(GameTestHelper helper) {
        Stage it = new Stage(helper, 5, 6, 44.0);
        Config.FIRST_CONTACT.set(false);
        RivalSceneController[] first = {null};
        helper.onEachTick(() -> {
            long t = it.since();
            if (t < 0) {
                return;
            }
            float max = it.zero.getMaxHealth();
            if (first[0] == null) {
                if (t == 15) {
                    it.zero.setTarget(it.king);
                    it.king.setTarget(it.zero);
                    it.zero.setHealth(max * 0.13F);
                    it.zero.hurt(helper.getLevel().damageSources().mobAttack(it.king), max);
                    Config.FIRST_CONTACT.set(true);
                    first[0] = it.now();
                    helper.assertTrue(it.zero.isAlive() && it.zero.isActive() && Math.abs(it.zero.getHealth() - max * 0.1F) < 1.0F, "the blow leaves him his last tenth: " + it.zero.getHealth() + " of " + max);
                    helper.assertTrue(first[0] != null && first[0].kind() == Kind.ROUND_ONE, "and King Ghidorah's to finish him");
                }
                return;
            }
            double n = first[0].n();
            if (!first[0].isOver()) {
                float share = it.zero.getHealth() / max;
                helper.assertTrue(t < 900, "it should be over by now: " + first[0].status());
                helper.assertTrue(it.zero.isAlive(), "he's not dead of it");
                if (first[0].scene() != null && n < RivalSceneScript.FIRST_BEAM - 1) {
                    helper.assertTrue(share > 0.09F, "nothing of it takes any off him before the first beam: " + share + " at " + n);
                } else if (n > RivalSceneScript.FIRST_BEAM + 1 && n < RivalSceneScript.SECOND_BEAM - 1) {
                    helper.assertTrue(Math.abs(share - 0.05F) < 0.002F, "the first beam leaves him a twentieth: " + share + " at " + n);
                } else if (n > RivalSceneScript.SECOND_BEAM + 1) {
                    helper.assertTrue(it.zero.getHealth() <= 1.0F, "the second leaves him nothing: " + it.zero.getHealth() + " at " + n);
                }
                return;
            }
            Config.FIRST_CONTACT.set(true);
            helper.assertTrue(first[0].why().equals("done") && n >= 533.0, "right through: " + first[0].why() + " at " + n);
            it.letGo("it's over");
            helper.assertTrue(it.zero.liesBeaten() && it.zero.ghidorahDowns() == 1, "he's down, once: " + it.zero.getPhase() + ", " + it.zero.ghidorahDowns());
            helper.assertTrue(it.zero.recoversIn() > 1190 && it.zero.recoversIn() <= 1200, "his whole minute, from now: " + it.zero.recoversIn() + " ticks left");
            helper.assertTrue(it.king.isAlive() && it.king.getHealth() > it.king.getMaxHealth() * 0.5F, "and King Ghidorah's none the worse");
            it.close();
        });
    }
}
