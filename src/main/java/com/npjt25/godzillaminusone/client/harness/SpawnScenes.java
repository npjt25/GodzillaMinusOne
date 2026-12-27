package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoHelm;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.entity.TakaoTile;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Monsters spawned the way players do it, on Easy: each one's egg by a real right click, /summon, and the night's own; on
 * land, and aboard the Takao (stood on her deck, and from a seat).
 */
final class SpawnScenes {
    /** Far from where everything else is looked at. */
    private static final Vec3 LAND = new Vec3(-3000.5, -60.0, 0.5);

    private SpawnScenes() {
    }

    private static Map<String, Supplier<? extends Item>> eggs() {
        Map<String, Supplier<? extends Item>> eggs = new LinkedHashMap<>();
        eggs.put("godzilla", ModItems.GODZILLA_SPAWN_EGG);
        eggs.put("godzilla_minus_zero", ModItems.GODZILLA_MINUS_ZERO_SPAWN_EGG);
        eggs.put("ghidorah", ModItems.GHIDORAH_SPAWN_EGG);
        eggs.put("king_ghidorah", ModItems.KING_GHIDORAH_SPAWN_EGG);
        eggs.put("g_ghidorah", ModItems.G_GHIDORAH_SPAWN_EGG);
        eggs.put("odo_island_monster", ModItems.ODO_ISLAND_MONSTER_SPAWN_EGG);
        eggs.put("husk", () -> Items.HUSK_SPAWN_EGG);
        return eggs;
    }

    private static boolean here(EntityType<?> type) {
        return one(type) != null;
    }

    private static Entity one(EntityType<?> type) {
        for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (e.getType() == type && e.isAlive()) {
                return e;
            }
        }
        return null;
    }

    private static EntityType<?> type(String name) {
        return name.equals("husk") ? EntityType.HUSK : EntityType.byString("godzillaminusone:" + name).orElseThrow();
    }

    private static void noMonsters(ServerLevel level) {
        List<Entity> all = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Player) && e.getType().getCategory() == MobCategory.MONSTER) {
                all.add(e);
            }
        }
        all.forEach(Entity::discard);
    }

    /** {@code egg} in the player's hand, here and there. */
    private static void hold(String what, Supplier<? extends Item> egg) {
        server("spawn: " + what + "'s egg in hand", level -> {
            ServerPlayer player = serverPlayer(level);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(egg.get()));
            player.getInventory().selected = 0;
        });
        once("spawn: in the first place", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.player.getInventory().selected = 0;
        });
        until("spawn: " + what + "'s egg is in hand", () -> Minecraft.getInstance().player.getMainHandItem().is(egg.get()), 100);
    }

    private static void rightClick() {
        once("spawn: right click", () -> {
            Minecraft mc = Minecraft.getInstance();
            log("spawn: the crosshair's on " + (mc.hitResult instanceof EntityHitResult hit ? hit.getEntity().getClass().getSimpleName()
                    : mc.hitResult == null ? "nothing" : mc.hitResult.getType().name()) + ", with " + mc.player.getMainHandItem());
            KeyMapping.click(mc.options.keyUse.getKey());
        });
    }

    static void land() {
        boolean[] meteor = {true, true};
        commands("gamerule mobGriefing false", "gamerule doMobSpawning false");
        server("spawn: no meteor", level -> {
            meteor[0] = Config.METEOR_ENTRANCE.get();
            Config.METEOR_ENTRANCE.set(false);
            meteor[1] = Config.STORM_ENTRANCE.get();
            Config.STORM_ENTRANCE.set(false);       // (nor a storm: King Ghidorah's up in it for the first 22 seconds)
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(level, LAND.x, LAND.y, LAND.z, 0.0F, 40.0F);
        });
        once("spawn: first person", () -> {
            ShotsHarness.view(null, null);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        waitTicks(60);
        for (String difficulty : new String[] {"easy", "peaceful"}) {
            commands("difficulty " + difficulty);
            for (Map.Entry<String, Supplier<? extends Item>> egg : eggs().entrySet()) {
                String name = egg.getKey();
                EntityType<?> type = type(name);
                server("spawn: put back", level -> serverPlayer(level).teleportTo(level, LAND.x, LAND.y, LAND.z, 0.0F, 40.0F));
                hold(name, egg.getValue());
                rightClick();
                if (difficulty.equals("peaceful")) {
                    waitTicks(20);
                    check("spawn: on peaceful, " + name + " is gone", () -> here(type) ? "still there" : null);
                    continue;
                }
                until("spawn: on " + difficulty + ", " + name + " comes out of its egg", () -> here(type), 40);
                waitTicks(15);
                check("spawn: on " + difficulty + ", " + name + " is still there", () -> here(type) ? null : "gone");
                server("spawn: away again", SpawnScenes::noMonsters);
                waitTicks(5);
                commands("summon " + EntityType.getKey(type) + " " + (LAND.x + 0.0) + " -60 30.5");
                waitTicks(15);
                check("spawn: on " + difficulty + ", " + name + " summoned is there", () -> here(type) ? null : "gone");
                server("spawn: away once more", SpawnScenes::noMonsters);
                waitTicks(5);
            }
        }
        // the night's own
        commands("difficulty easy", "time set 18000", "gamerule doMobSpawning true");
        int[] most = {0};
        until("spawn: on easy, the night brings its own monsters", () -> {
            int n = 0;
            for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
                n += e.getType().getCategory() == MobCategory.MONSTER && e.isAlive() ? 1 : 0;
            }
            most[0] = Math.max(most[0], n);
            return n >= 4;
        }, 600);
        once("spawn: how many", () -> log("spawn: " + most[0] + " of the night's monsters at once"));
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "difficulty normal", "time set 6000");
        server("spawn: as it was", level -> {
            noMonsters(level);
            Config.METEOR_ENTRANCE.set(meteor[0]);
            Config.STORM_ENTRANCE.set(meteor[1]);
        });
        waitTicks(10);
    }

    // ------------------------------------------------------------------ aboard the Takao

    private static TakaoEntity ship(ServerLevel level) {
        for (Entity e : level.getAllEntities()) {
            if (e instanceof TakaoEntity ship && !ship.isRemoved()) {
                return ship;
            }
        }
        throw new IllegalStateException("she's not there");
    }

    private static TakaoEntity ship() {
        return ShotsHarness.find(TakaoEntity.class);
    }

    private static void onDeck() {
        server("spawn: stood on her deck, facing out to starboard", level -> {
            ServerPlayer player = serverPlayer(level);
            player.stopRiding();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            TakaoEntity ship = ship(level);
            double floor = TakaoShape.get().floor(6.5, 36.0, 8.0);
            Vec3 at = ship.pose().at(6.5, floor + 0.1, 36.0);
            player.teleportTo(level, at.x, at.y, at.z, ship.pose().yaw() + 90.0F, 55.0F);
        });
        waitTicks(25);
    }

    /** How far {@code e} is off her side (her beam's 10 each way), and that it's to starboard. */
    private static String abeam(Entity e) {
        Vec3 on = ship().pose().on(e.position());
        log(String.format("spawn: he's %.0f to starboard, %.0f up and %.0f forward of the middle of her", on.x, on.y, on.z));
        return on.x > 45.0 && on.x < 220.0 && Math.abs(on.z - 36.0) < 90.0 ? null : "at " + on + " on her";
    }

    static void aboard() {
        Minecraft mc = Minecraft.getInstance();
        commands("difficulty easy");
        server("spawn: she's stopped", level -> {
            TakaoEntity ship = ship(level);
            ship.setThrottle(TakaoHelm.Throttle.STOP);
            ship.helm().speed = 0.0;
        });
        onDeck();
        hold("husk", () -> Items.HUSK_SPAWN_EGG);
        check("spawn: her deck's under the crosshair", () -> mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof TakaoTile ? null
                : "it's " + (mc.hitResult == null ? "nothing" : mc.hitResult.getType()));
        rightClick();
        until("spawn: a husk comes out of its egg on her deck", () -> here(EntityType.HUSK), 40);
        waitTicks(30);
        check("spawn: it stands on her deck, and nobody's been put in a seat", () -> {
            Entity husk = one(EntityType.HUSK);
            if (husk == null || mc.player.isPassenger()) {
                return husk == null ? "no husk" : "in seat " + ship().seatOf(mc.player);
            }
            Vec3 on = ship().pose().on(husk.position());
            return on.y > 5.0 && Math.abs(on.x) < 10.5 ? null : "at " + on + " on her";
        });
        server("spawn: no husk", SpawnScenes::noMonsters);
        onDeck();
        hold("godzilla_minus_zero", ModItems.GODZILLA_MINUS_ZERO_SPAWN_EGG);
        rightClick();
        until("spawn: from her deck, Minus Zero comes out of his egg", () -> here(ModEntities.GODZILLA_MINUS_ZERO.get()), 40);
        waitTicks(15);
        check("spawn: he's in the sea, off the side they're facing", () -> {
            Entity zero = one(ModEntities.GODZILLA_MINUS_ZERO.get());
            return zero == null ? "he's not there" : mc.player.isPassenger() ? "they've been put in a seat" : abeam(zero);
        });
        shot("spawn_from_her_deck");
        server("spawn: no Minus Zero", SpawnScenes::noMonsters);
        server("spawn: in her captain's seat", level -> {
            ServerPlayer player = serverPlayer(level);
            player.startRiding(ship(level), true);
        });
        until("spawn: seated", () -> mc.player.getVehicle() instanceof TakaoEntity, 40);
        hold("godzilla", ModItems.GODZILLA_SPAWN_EGG);
        waitTicks(25);
        once("spawn: looking out to starboard", () -> {
            mc.player.setYRot(ship().pose().yaw() + 90.0F);
            mc.player.setXRot(9.0F);
        });
        until("spawn: it's drawn from there", () -> Math.abs(net.minecraft.util.Mth.wrapDegrees(
                mc.gameRenderer.getMainCamera().getYRot() - ship().pose().yaw() - 90.0F)) < 5.0F, 100);
        rightClick();
        until("spawn: from her captain's seat, Godzilla comes out of his egg", () -> here(ModEntities.GODZILLA.get()), 40);
        waitTicks(15);
        check("spawn: he's in the sea, off the side they're looking", () -> {
            Entity g = one(ModEntities.GODZILLA.get());
            return g == null ? "he's not there" : abeam(g);
        });
        shot("spawn_from_her_seat");
        server("spawn: nobody about", level -> {
            noMonsters(level);
            serverPlayer(level).stopRiding();
            serverPlayer(level).getInventory().clearContent();      // (an egg in hand, the right button's the egg's, not the guns')
        });
        commands("difficulty normal");
        waitTicks(10);
    }
}
