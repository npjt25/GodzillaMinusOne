package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LiftedBlocksEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * King Ghidorah's blue anti-gravity beam (AntiGravityFieldEntity, LiftedBlocksEntity): everything round where it strikes
 * floats up, the street and its houses in pieces, and is slammed down again.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class AntiGravityGameTests {
    private static final String FLOOR = "test_floor";
    /** Up in the open air: the tests' own pockets are deep under the ground. */
    private static final int SKY = 250;
    /** How far ahead of him the street is. */
    private static final int STREET = 60;

    /** A street of grass on bedrock, with a brick house in it (hollow, 8 by 8 by 7), forced loaded till it's closed. */
    private static final class Street {
        final ServerLevel level;
        final BlockPos middle;
        final BlockPos house;
        private final List<BlockPos> spots = new ArrayList<>();

        Street(GameTestHelper helper) {
            this.level = helper.getLevel();
            BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
            this.middle = new BlockPos(base.getX(), SKY, base.getZ() + STREET);
            this.house = this.middle.offset(3, 0, 1);
            for (int x = -2; x <= 2; x++) {
                for (int z = -1; z <= 6; z++) {
                    int cx = (base.getX() >> 4) + x;
                    int cz = (base.getZ() >> 4) + z;
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, SKY, cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, -5, -8), p.offset(7, -1, 7))) {
                    this.level.setBlock(at, (at.getY() == SKY - 5 ? Blocks.BEDROCK : at.getY() == SKY - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
                }
            }
            for (BlockPos at : BlockPos.betweenClosed(this.house, this.house.offset(7, 6, 7))) {
                BlockPos in = at.subtract(this.house);
                if (in.getX() == 0 || in.getX() == 7 || in.getZ() == 0 || in.getZ() == 7 || in.getY() == 6) {
                    this.level.setBlock(at, Blocks.BRICKS.defaultBlockState(), 2);
                }
            }
        }

        int bricks() {
            int n = 0;
            for (BlockPos at : BlockPos.betweenClosed(this.house, this.house.offset(7, 6, 7))) {
                n += this.level.getBlockState(at).is(Blocks.BRICKS) ? 1 : 0;
            }
            return n;
        }

        int holes() {
            int n = 0;
            for (BlockPos at : BlockPos.betweenClosed(this.middle.offset(-14, -1, -14), this.middle.offset(14, -1, 14))) {
                n += this.level.getBlockState(at).isAir() ? 1 : 0;
            }
            return n;
        }

        boolean ready() {
            return ChunkWaits.notTicking(this.level, this.spots).isEmpty();
        }

        List<LiftedBlocksEntity> pieces() {
            return this.level.getEntitiesOfClass(LiftedBlocksEntity.class, new AABB(this.middle).inflate(60.0));
        }

        void close() {
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, -5, -8), p.offset(7, 12, 7))) {
                    this.level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            for (Entity e : this.level.getEntitiesOfClass(Entity.class, new AABB(this.middle).inflate(90.0),
                    e -> e instanceof LiftedBlocksEntity || e instanceof AntiGravityFieldEntity || e instanceof KingGhidorahEntity
                            || e instanceof net.minecraft.world.entity.item.ItemEntity)) {
                e.discard();
            }
            this.spots.forEach(p -> this.level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
            Destruction.stopBlasts(this.level);
        }
    }

    private static <T extends Entity> T put(Street street, EntityType<T> type, double x, double z) {
        T e = type.create(street.level);
        if (e == null) {
            throw new IllegalStateException("no " + type);
        }
        e.moveTo(street.middle.getX() + 0.5 + x, SKY, street.middle.getZ() + 0.5 + z, 0.0F, 0.0F);
        street.level.addFreshEntity(e);
        return e;
    }

    private static KingGhidorahEntity ghidorah(Street street) {
        KingGhidorahEntity g = put(street, ModEntities.KING_GHIDORAH.get(), 0.0, -STREET);
        g.setYBodyRot(0.0F);
        g.setYHeadRot(0.0F);
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        g.setDigs(false);
        return g;
    }

    /**
     * He lifts a pig in the middle of a street: up with it go a villager, a minecart, a tank, the Shinsei Maru, the house
     * and some of the ground; he slams it all down, and none of it's left in the air.
     */
    @GameTest(template = FLOOR, batch = "gmo_anti_gravity", timeoutTicks = 420)
    public static void theBlueBeamLiftsAWholeStreetAndSlamsItDown(GameTestHelper helper) {
        Street street = new Street(helper);
        KingGhidorahEntity g = ghidorah(street);
        Pig pig = put(street, EntityType.PIG, 0.0, 0.0);
        pig.setInvulnerable(true);
        Villager villager = put(street, EntityType.VILLAGER, -4.0, 3.0);
        Minecart cart = put(street, EntityType.MINECART, -3.0, -6.0);
        TankEntity tank = put(street, ModEntities.TANK.get(), 8.0, -6.0);
        ShinseiMaruEntity ship = put(street, ModEntities.SHINSEI_MARU.get(), -13.0, -10.0);
        Entity[] floats = {pig, villager, cart, tank, ship};
        String[] names = {"the pig", "the villager", "the minecart", "the tank", "the Shinsei Maru"};
        double[] highest = new double[floats.length];
        long[] from = {-1};
        int[] bricks = {0};
        AntiGravityFieldEntity[] field = {null};
        float[] health = {0.0F};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (street.ready() && pig.onGround()) {
                    from[0] = helper.getTick();
                    helper.assertTrue(street.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING), "(mobGriefing's on here)");
                    bricks[0] = street.bricks();
                    health[0] = villager.getHealth();
                    g.startLift(pig);
                }
                return;
            }
            long t = helper.getTick() - from[0];
            if (t < KingGhidorahEntity.BEAM_END_AT - 1) {
                for (int i = 0; i < floats.length; i++) {
                    highest[i] = Math.max(highest[i], floats[i].getY() - SKY);
                }
            }
            if (field[0] == null) {
                field[0] = g.antiGravity();
                helper.assertTrue(field[0] != null || t < KingGhidorahEntity.Head.MIDDLE.fireAt + 3, "his beams should have opened it by now");
            }
            if (t == KingGhidorahEntity.BEAM_END_AT - 4) {
                for (int i = 0; i < floats.length; i++) {
                    helper.assertTrue(highest[i] > 9.0, names[i] + " should be floating, went up " + highest[i] + " blocks");
                    helper.assertTrue(floats[i].isAlive(), names[i] + " should be whole till it comes down");
                }
                helper.assertTrue(field[0].vehiclesHeld() == 3, "three vehicles in it, not " + field[0].vehiclesHeld());
                helper.assertTrue(street.bricks() < bricks[0] / 10, "the house should have been torn loose: " + street.bricks() + " of " + bricks[0] + " bricks left");
                List<LiftedBlocksEntity> pieces = street.pieces();
                int floating = pieces.stream().filter(p -> p.made().stream().anyMatch(s -> s.is(Blocks.BRICKS))).mapToInt(LiftedBlocksEntity::count).sum();
                helper.assertTrue(floating >= bricks[0] * 0.9, "its bricks should all be floating there: " + floating + " of " + bricks[0]);
                helper.assertTrue(street.holes() > 40, "and some of the ground: " + street.holes());
                // (a piece of the ground is the top half of its four blocks: its own place is two under its lowest)
                double lowest = pieces.stream().mapToDouble(Entity::getY).min().orElse(-99.0) + 2.0;
                helper.assertTrue(lowest > SKY && pieces.stream().noneMatch(LiftedBlocksEntity::isFalling), "all of it up in the air, the lowest "
                        + (lowest - SKY) + " blocks up");
                return;
            }
            if (t > KingGhidorahEntity.BEAM_END_AT + 4 && t < KingGhidorahEntity.BEAM_END_AT + 45) {
                helper.assertTrue(field[0].isLetGo() && street.pieces().stream().allMatch(LiftedBlocksEntity::isFalling), "he should be slamming it down");
            }
            if (t == KingGhidorahEntity.BEAM_END_AT + 45) {
                helper.assertTrue(street.pieces().isEmpty(), street.pieces().size() + " pieces still in the air");
                helper.assertTrue(pig.getY() < SKY + 6.0, "the pig " + (pig.getY() - SKY) + " blocks up still");
                helper.assertTrue(!villager.isAlive() || villager.getHealth() < health[0] - 3.0F, "the villager should be hurt, " + villager.getHealth());
                helper.assertTrue(cart.isRemoved() && !tank.isAlive() && ship.isRemoved(), "what he slammed down should be wrecked: the minecart "
                        + cart.isRemoved() + ", the tank " + !tank.isAlive() + ", the Shinsei Maru " + ship.isRemoved());
            }
            if (t == KingGhidorahEntity.BEAM_END_AT + 130) {
                helper.assertTrue(field[0].isRemoved(), "and nothing left of what his beams opened");
                for (Entity e : floats) {
                    e.discard();
                }
                g.discard();
                street.close();
                helper.succeed();
            }
        });
    }

    /** With mobGriefing off it lifts creatures (Godzilla, who happens to be there, too), and not a block; and cut short, what it held just falls. */
    @GameTest(template = FLOOR, batch = "gmo_anti_gravity_spares", timeoutTicks = 260)
    public static void withoutMobGriefingItLeavesTheStreetAlone(GameTestHelper helper) {
        MobGriefing.off(helper);
        Street street = new Street(helper);
        KingGhidorahEntity g = ghidorah(street);
        Pig pig = put(street, EntityType.PIG, 0.0, 0.0);
        Pig other = put(street, EntityType.PIG, -6.0, 4.0);
        pig.setInvulnerable(true);
        other.setInvulnerable(true);
        GodzillaEntity godzilla = put(street, ModEntities.GODZILLA.get(), 0.0, 14.0);
        godzilla.skipIntro();
        godzilla.setNoAi(true);
        godzilla.setWalkFloorY(Integer.MIN_VALUE);
        long[] from = {-1};
        int[] bricks = {0};
        AntiGravityFieldEntity[] field = {null};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (street.ready() && pig.onGround()) {
                    from[0] = helper.getTick();
                    bricks[0] = street.bricks();
                    godzilla.setNoAi(false);        // (a mob with its AI off isn't moved)
                    g.startLift(pig);
                }
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == 80) {
                field[0] = g.antiGravity();
                helper.assertTrue(field[0] != null && field[0].torn() == 0 && street.pieces().isEmpty(), "no blocks torn loose");
                helper.assertTrue(street.bricks() == bricks[0] && street.holes() == 0, "the street as it was");
                helper.assertTrue(other.getY() > SKY + 8.0, "the other pig floating, " + (other.getY() - SKY));
                helper.assertTrue(godzilla.getY() > SKY + 12.0 && godzilla.isHeldAloft(), "Godzilla floating, " + (godzilla.getY() - SKY));
                g.discard();
            }
            if (t == 84) {
                helper.assertTrue(field[0].isLetGo(), "he's gone, and it with him");
            }
            if (t == 200) {
                helper.assertTrue(field[0].isRemoved() && other.getY() < SKY + 2.0, "it's over, and the pig's down");
                // (on the ground, or on the house he came down on: it's 7 high, and still there)
                helper.assertTrue(godzilla.getY() < SKY + 7.5 && godzilla.onGround() && !godzilla.isHeldAloft(), "and Godzilla: " + (godzilla.getY() - SKY));
                godzilla.discard();
                pig.discard();
                other.discard();
                street.close();
                helper.succeed();
            }
        });
    }

    /** A piece saved in the air is loaded with all its blocks, and falls, and leaves some of them lying there. */
    @GameTest(template = FLOOR, batch = "gmo_anti_gravity_saved", timeoutTicks = 200)
    public static void aPieceSavedInTheAirComesDown(GameTestHelper helper) {
        Street street = new Street(helper);
        LiftedBlocksEntity[] loaded = {null};
        helper.onEachTick(() -> {
            if (loaded[0] == null) {
                if (!street.ready()) {
                    return;
                }
                CompoundTag tag = new CompoundTag();
                net.minecraft.nbt.ListTag blocks = new net.minecraft.nbt.ListTag();
                for (int i = 0; i < 64; i++) {
                    CompoundTag one = net.minecraft.nbt.NbtUtils.writeBlockState(Blocks.GOLD_BLOCK.defaultBlockState());
                    one.putInt("At", i);
                    blocks.add(one);
                }
                tag.put("Blocks", blocks);
                LiftedBlocksEntity first = ModEntities.LIFTED_BLOCKS.get().create(street.level);
                first.load(tag);
                first.setPos(street.middle.getX() - 6.0, SKY + 20.0, street.middle.getZ() - 6.0);
                CompoundTag saved = first.saveWithoutId(new CompoundTag());
                loaded[0] = ModEntities.LIFTED_BLOCKS.get().create(street.level);
                loaded[0].load(saved);
                helper.assertTrue(loaded[0].count() == 64 && loaded[0].isFalling(), "all its blocks, falling: " + loaded[0].count());
                street.level.addFreshEntity(loaded[0]);
                return;
            }
            if (loaded[0].isRemoved()) {
                int gold = 0;
                for (BlockPos at : BlockPos.betweenClosed(street.middle.offset(-12, -1, -12), street.middle.offset(0, 8, 0))) {
                    gold += street.level.getBlockState(at).is(Blocks.GOLD_BLOCK) ? 1 : 0;
                }
                helper.assertTrue(gold > 8 && gold <= 32, "some of it left as rubble where it came down: " + gold);
                street.close();
                helper.succeed();
            }
        });
    }
}
