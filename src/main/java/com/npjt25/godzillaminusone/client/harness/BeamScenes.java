package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LiftedBlocksEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.untilServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * King Ghidorah's two beams, in the game, on a village street with a tank, a minecart, a boat and villagers in it: the blue
 * anti-gravity beams lift all of it and slam it down; again, with Godzilla Minus Zero lifted out of the middle of it; and
 * the golden gravity beams, by day and by night, seen from the side, close to and head on. (What they do is tested in
 * gametest.AntiGravityGameTests: these are the pictures. CI's beams-shaders job takes them with a shader pack on.)
 */
final class BeamScenes {
    private static final Vec3 AT = new Vec3(3900.5, -60.0, 400.5);
    /** The middle of the first street and of the second, and of the houses his golden beams are for. */
    private static final Vec3 STREET = AT.add(0.0, 0.0, 85.0);
    private static final Vec3 SECOND = AT.add(-120.0, 0.0, 85.0);
    private static final Vec3 THIRD = AT.add(120.0, 0.0, 85.0);

    /** How many times slower than real his beams are here with a shader pack on (there's no graphics card to draw them with). */
    static final int PACE = ShotsHarness.SCENE.equals("beams") ? 6 : 2;

    private BeamScenes() {
    }

    @Nullable
    private static <T extends Entity> T client(Class<T> type) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (type.isInstance(e) && !(e instanceof GGhidorahEntity) && !e.isRemoved() && e.position().distanceTo(AT) < 400.0) {
                return type.cast(e);
            }
        }
        return null;
    }

    private static int floating() {
        int n = 0;
        for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
            n += e instanceof LiftedBlocksEntity ? 1 : 0;
        }
        return n;
    }

    @Nullable
    private static <T extends Entity> T onServer(ServerLevel level, Class<T> type) {
        List<T> all = level.getEntitiesOfClass(type, new AABB(AT, AT).inflate(400.0));
        return all.isEmpty() ? null : all.get(0);
    }

    private static void fill(ServerLevel level, BlockPos from, int x, int y, int z, int dx, int dy, int dz, Block block) {
        for (BlockPos p : BlockPos.betweenClosed(from.offset(x, y, z), from.offset(x + dx - 1, y + dy - 1, z + dz - 1))) {
            level.setBlock(p, block.defaultBlockState(), 2);
        }
    }

    /** A road along x with a pavement either side of it, three houses on each, lamps between them. */
    static void street(ServerLevel level, Vec3 middle) {
        BlockPos c = BlockPos.containing(middle);
        fill(level, c, -40, -1, -4, 81, 1, 9, Blocks.GRAY_CONCRETE);
        for (int x = -38; x < 40; x += 6) {
            fill(level, c, x, -1, 0, 3, 1, 1, Blocks.WHITE_CONCRETE);
        }
        fill(level, c, -40, -1, -6, 81, 1, 2, Blocks.SMOOTH_STONE);
        fill(level, c, -40, -1, 5, 81, 1, 2, Blocks.SMOOTH_STONE);
        Block[] walls = {Blocks.BRICKS, Blocks.WHITE_TERRACOTTA, Blocks.OAK_PLANKS, Blocks.STONE_BRICKS, Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.BRICKS};
        Block[] roofs = {Blocks.DARK_OAK_PLANKS, Blocks.DEEPSLATE_TILES, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.DEEPSLATE_TILES, Blocks.SPRUCE_PLANKS};
        for (int i = 0; i < 6; i++) {
            int x = -20 + (i % 3) * 15;
            int z = i < 3 ? 8 : -17;
            int high = 6 + (i * 5) % 4;
            fill(level, c, x, 0, z, 10, high, 10, walls[i]);
            fill(level, c, x + 1, 0, z + 1, 8, high, 8, Blocks.AIR);
            for (int k = 0; k < 5; k++) {
                fill(level, c, x + k, high + k, z, 10 - 2 * k, 1, 10, roofs[i]);
            }
            int front = i < 3 ? z : z + 9;
            fill(level, c, x + 2, 2, front, 2, 2, 1, Blocks.GLASS);
            fill(level, c, x + 6, 2, front, 2, 2, 1, Blocks.GLASS);
            fill(level, c, x + 4, 0, front, 2, 3, 1, Blocks.AIR);
            int lamp = i < 3 ? 6 : -6;
            fill(level, c, x - 3, 0, lamp, 1, 5, 1, Blocks.COBBLESTONE_WALL);
            fill(level, c, x - 3, 5, lamp, 1, 1, 1, Blocks.GLOWSTONE);
        }
    }

    private static void put(ServerLevel level, EntityType<?> type, Vec3 at, float yaw) {
        Entity e = type.create(level);
        e.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        level.addFreshEntity(e);
    }

    private static void face(Entity e, Vec3 at) {
        Vec3 to = at.subtract(e.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0);
        e.setYRot(yaw);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
    }

    /** The server's own King Ghidorah does something, faced towards {@code at}. */
    private static void his(String what, Vec3 at, java.util.function.BiConsumer<ServerLevel, KingGhidorahEntity> action) {
        server("beams: " + what, level -> {
            KingGhidorahEntity g = onServer(level, KingGhidorahEntity.class);
            if (g != null) {
                face(g, at);
                action.accept(level, g);
            }
        });
    }

    private static void at(String what, int action, int ticks) {
        until("beams: " + what, () -> {
            KingGhidorahEntity g = client(KingGhidorahEntity.class);
            return g != null && g.getAction() == action && g.getActionTicks() >= ticks;
        }, 200);
    }

    private static void idle(String what) {
        until("beams: " + what, () -> {
            KingGhidorahEntity g = client(KingGhidorahEntity.class);
            return g != null && g.getAction() == KingGhidorahEntity.ACTION_NONE;
        }, 400);
    }

    /** Godzilla Minus One, a village in front of him: he goes into it, and what's built there comes down. */
    private static void village() {
        BlockPos corner = BlockPos.containing(AT.add(-20.0, 0.0, -150.0));
        server("beams: a village, and Godzilla", level -> {
            KingGhidorahEntity king = onServer(level, KingGhidorahEntity.class);
            if (king != null) {
                king.discard();
            }
            street(level, Vec3.atBottomCenterOf(corner));
            GodzillaEntity g = ModEntities.GODZILLA.get().create(level);
            g.moveTo(corner.getX() - 62.0, corner.getY(), corner.getZ() - 6.0, -90.0F, 0.0F);
            g.skipIntro();
            g.setBreathCooldown(20 * 600);
            level.addFreshEntity(g);
        });
        camera("beams: the village", Vec3.atLowerCornerOf(corner).add(30.0, 40.0, 78.0), Vec3.atLowerCornerOf(corner).add(-12.0, 12.0, 0.0), 80);
        waitTicks(60);
        shot("village_godzilla_1");
        int[] was = {0};
        server("beams: how much of it stands", level -> was[0] = built(level, corner));
        for (int part = 2; part <= 3; part++) {
            int left = part == 2 ? 75 : 35;
            untilServer("beams: " + left + "% of the village left", level -> built(level, corner) * 100 < was[0] * left, 2400);
            shot("village_godzilla_" + part);
            checkServer("beams: Godzilla's feet are on the ground in the village", level -> {
                GodzillaEntity g = onServer(level, GodzillaEntity.class);
                return g != null && g.getY() < corner.getY() + 3.0 ? null : g == null ? "he's gone" : "he's " + (g.getY() - corner.getY()) + " blocks up";
            });
        }
        server("beams: King Ghidorah back", level -> {
            GodzillaEntity g = onServer(level, GodzillaEntity.class);
            if (g != null) {
                g.discard();
            }
            KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
            king.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
            king.setNoAi(true);
            level.addFreshEntity(king);
            face(king, THIRD);
        });
    }

    private static int built(ServerLevel level, BlockPos middle) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-22, 0, -18), middle.offset(22, 14, 18))) {
            n += level.getBlockState(p).isAir() ? 0 : 1;
        }
        return n;
    }

    static void script() {
        commands("time set 6000", "weather clear", "gamerule mobGriefing true", "kill @e[type=godzillaminusone:king_ghidorah]",
                "kill @e[type=godzillaminusone:godzilla_minus_zero]");
        once("beams: seeing 12 chunks", () -> {
            Minecraft.getInstance().options.renderDistance().set(12);
            Minecraft.getInstance().options.simulationDistance().set(12);
        });
        camera("beams: the street", STREET.add(52.0, 30.0, -46.0), STREET.add(0.0, 14.0, 0.0), 75);
        waitTicks(80);
        server("beams: three streets, and him", level -> {
            street(level, STREET);
            street(level, SECOND);
            street(level, THIRD);
            put(level, ModEntities.TANK.get(), STREET.add(-8.0, 0.0, 1.0), 60.0F);
            put(level, ModEntities.SHINDEN.get(), STREET.add(9.0, 0.0, -1.0), 100.0F);
            put(level, EntityType.MINECART, STREET.add(3.0, 0.0, 4.0), 20.0F);
            put(level, EntityType.BOAT, STREET.add(-2.0, 0.0, -4.0), -40.0F);
            for (int i = 0; i < 6; i++) {
                put(level, EntityType.VILLAGER, STREET.add(-14.0 + 5.0 * i, 0.0, i % 2 == 0 ? 5.5 : -5.5), i * 60.0F);
            }
            KingGhidorahEntity g = ModEntities.KING_GHIDORAH.get().create(level);
            g.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
            g.setNoAi(true);
            level.addFreshEntity(g);
            face(g, STREET);
        });
        waitTicks(40);
        shot("beams_street_before");
        slow(PACE);

        // the blue ones
        his("his anti-gravity beams at the street", STREET, (level, g) -> {
            List<Villager> all = level.getEntitiesOfClass(Villager.class, new AABB(STREET, STREET).inflate(30.0));      // (they wander)
            if (!all.isEmpty()) {
                g.startLift(all.get(0));
            }
        });
        at("the street rising", KingGhidorahEntity.ACTION_LIFT, KingGhidorahEntity.Head.MIDDLE.fireAt + 22);
        shot("beams_blue_rising");
        at("the street up in the air", KingGhidorahEntity.ACTION_LIFT, KingGhidorahEntity.BEAM_END_AT - 22);
        check("beams: the street in the air on this client", () -> {
            AntiGravityFieldEntity field = client(AntiGravityFieldEntity.class);
            int n = floating();
            log("beams: " + n + " pieces of the street floating on this client");
            return field == null ? "nothing where his beams strike" : n > 40 ? null : "only " + n + " pieces";
        });
        shot("beams_blue_street");
        camera("beams: under it", STREET.add(26.0, 3.0, -20.0), STREET.add(-4.0, 20.0, 4.0), 85);
        shot("beams_blue_street_below");
        slow(1);
        until("beams: slammed down", () -> floating() == 0 && client(AntiGravityFieldEntity.class) == null, 300);
        checkServer("beams: nothing left floating", level -> level.getEntitiesOfClass(LiftedBlocksEntity.class, new AABB(AT, AT).inflate(300.0)).isEmpty()
                ? null : "some still there");
        camera("beams: the street after", STREET.add(52.0, 30.0, -46.0), STREET.add(0.0, 8.0, 0.0), 75);
        waitTicks(20);
        shot("beams_blue_after");
        idle("the blue ones over");

        // Godzilla Minus Zero, lifted out of the middle of the next one
        server("beams: Minus Zero in the next street", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            zero.moveTo(SECOND.x, SECOND.y, SECOND.z, 0.0F, 0.0F);
            zero.skipIntro();
            zero.setNoAi(true);
            level.addFreshEntity(zero);
            face(zero, AT);
        });
        // (within 12 chunks of him: any further off and he isn't running, nor sent to this client)
        camera("beams: Minus Zero and him", AT.add(-118.0, 38.0, -39.0), AT.add(-60.0, 50.0, 42.0), 78);
        waitTicks(40);
        slow(PACE);
        his("his anti-gravity beams at Minus Zero", SECOND, (level, g) -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            if (zero != null) {
                zero.setNoAi(false);        // (a mob with its AI off isn't moved)
                g.startLift(zero);
            }
        });
        at("Minus Zero in the air", KingGhidorahEntity.ACTION_LIFT, KingGhidorahEntity.BEAM_END_AT - 20);
        check("beams: Minus Zero lifted, on this client", () -> {
            GodzillaMinusZeroEntity zero = client(GodzillaMinusZeroEntity.class);
            log("beams: Minus Zero " + (zero == null ? "gone" : String.format("%.1f blocks up", zero.getY() + 60.0)));
            return zero != null && zero.getY() > -45.0 && zero.isHeldAloft() ? null : "not lifted";
        });
        shot("beams_blue_minus_zero");
        slow(1);
        camera("beams: where he's slammed down", SECOND.add(75.0, 34.0, 62.0), SECOND.add(0.0, 12.0, 0.0), 75);
        untilServer("beams: slammed down on his body", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && zero.isFelled();
        }, 200);
        waitTicks(12);
        shot("beams_slammed");
        untilServer("beams: up again", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && !zero.isKnockedBack();
        }, 200);
        idle("slammed down again");

        // a building flung at his head
        BlockPos house = BlockPos.containing(AT.add(-52.0, 0.0, 34.0));
        server("beams: a house, and Minus Zero back where he was", level -> {
            fill(level, house, 0, 0, 0, 11, 9, 11, Blocks.BRICKS);
            fill(level, house, 1, 1, 1, 9, 7, 9, Blocks.AIR);
            fill(level, house, 0, 9, 0, 11, 1, 11, Blocks.DARK_OAK_PLANKS);
            fill(level, house, 3, 3, 0, 2, 3, 1, Blocks.GLASS);
            fill(level, house, 7, 3, 0, 2, 3, 1, Blocks.GLASS);
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            if (zero != null) {
                zero.moveTo(SECOND.x, SECOND.y, SECOND.z, zero.getYRot(), 0.0F);
                face(zero, AT);
                zero.setNoAi(true);
            }
        });
        camera("beams: the building, and both of them", AT.add(-112.0, 44.0, -52.0), AT.add(-56.0, 38.0, 44.0), 82);
        waitTicks(50);
        slow(PACE);
        his("a building picked up", SECOND, (level, g) -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            if (zero != null) {
                zero.setNoAi(false);
                zero.setBreathCooldown(20 * 600);
                g.startThrow(zero, house.offset(5, 9, 5));
            }
        });
        at("the building held up in front of him", KingGhidorahEntity.ACTION_LIFT, KingGhidorahEntity.BEAM_END_AT - 24);
        shot("beams_building_held");
        untilServer("beams: it strikes his head", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && zero.isKnockedBack();
        }, 200);
        waitTicks(1);
        shot("beams_building_strikes");
        slow(1);
        untilServer("beams: out cold", level -> {
            GodzillaMinusZeroEntity zero = onServer(level, GodzillaMinusZeroEntity.class);
            return zero != null && zero.isFelled();
        }, 100);
        waitTicks(30);
        shot("beams_knocked_out");
        idle("the building thrown");
        commands("kill @e[type=godzillaminusone:godzilla_minus_zero]");
        if (!ShotsHarness.SCENE.equals("beams")) {
            village();
        }

        // the golden ones
        camera("beams: golden, from the side", AT.add(130.0, 30.0, -55.0), AT.add(60.0, 26.0, 40.0), 85);
        waitTicks(60);
        slow(PACE);
        his("his gravity beams at the third street", THIRD, (level, g) -> g.startBeam(THIRD.add(0.0, 4.0, 0.0)));
        at("all three firing", KingGhidorahEntity.ACTION_BEAM, 44);
        check("beams: his heads face along their beams", () -> {
            KingGhidorahEntity g = client(KingGhidorahEntity.class);
            return g == null ? "gone" : GGhidorahScenes.headsAlongBeams("beams", g, -90.0, head -> g.beamEnd(head, g.position().add(g.drawnMouths[head.ordinal()]), g.getAim()));
        });
        shot("beams_gold_side");
        camera("beams: golden, where they strike", AT.add(60.0, 18.0, 132.0), THIRD.add(-20.0, 16.0, -14.0), 80);
        waitTicks(6);       // (the land there has to be drawn first)
        shot("beams_gold_strike");
        camera("beams: golden, his mouths", AT.add(52.0, 62.0, 78.0), AT.add(14.0, 58.0, 18.0), 60);
        waitTicks(4);
        shot("beams_gold_mouths");
        slow(1);
        idle("the golden ones over");
        commands("time set 18000");
        camera("beams: golden, by night", AT.add(-55.0, 24.0, 120.0), AT.add(26.0, 34.0, 26.0), 85);
        waitTicks(60);
        slow(PACE);
        his("his gravity beams, by night", THIRD, (level, g) -> g.startBeam(THIRD.add(-8.0, 0.0, 0.0)));
        at("all three firing by night", KingGhidorahEntity.ACTION_BEAM, 44);
        shot("beams_gold_night");
        slow(1);
        idle("done");
        commands("time set 6000", "kill @e[type=godzillaminusone:king_ghidorah]", "kill @e[type=villager]", "kill @e[type=item]");
        once("beams: the camera back, seeing 8 chunks again", () -> {
            view(null, null);
            Minecraft.getInstance().options.renderDistance().set(8);
            Minecraft.getInstance().options.simulationDistance().set(8);
        });
        waitTicks(5);
    }
}
