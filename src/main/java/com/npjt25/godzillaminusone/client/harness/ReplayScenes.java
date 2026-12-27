package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.network.RegistryNumbersPacket;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * With ReForgedPlay Mod (the Replay Mod for Forge) in the game: a world whose numbers aren't the game's own (as one made
 * with other mods, or an older version of this one), recorded by it as it's played, then played back, first without what
 * {@link RegistryNumbersPacket} put in the recording, then with it.
 */
final class ReplayScenes {
    /** Whose numbers this world has the wrong way round: the mod's creatures', and minecarts'. */
    private static final Map<String, String> SWAPPED = new LinkedHashMap<>(Map.of(
            "godzillaminusone:godzilla", "minecraft:minecart",
            "godzillaminusone:king_ghidorah", "minecraft:chest_minecart",
            "godzillaminusone:shinsei_maru", "minecraft:furnace_minecart"));

    private static String world;
    private static File levelDat;
    private static int recordings;

    static void script() {
        server("which world", level -> {
            levelDat = level.getServer().getWorldPath(LevelResource.LEVEL_DATA_FILE).toAbsolutePath().normalize().toFile();
            world = levelDat.getParentFile().getName();
        });
        once("its recordings saved without asking what to call them", ReplayScenes::saveWithoutAsking);
        leave();
        once("the world's numbers changed", ReplayScenes::swap);
        once("open it again", () -> {
            Minecraft mc = Minecraft.getInstance();
            recordings = recordings().length;
            mc.createWorldOpenFlows().loadLevel(new TitleScreen(), world);
        });
        until("replay: the world's open again", ReplayScenes::playing, 1800);
        waitTicks(60);
        checkServer("replay: this world's numbers aren't the game's own", level -> {
            log("replay: Godzilla's number in this world is " + BuiltInRegistries.ENTITY_TYPE.getId(ModEntities.GODZILLA.get())
                    + ", a minecart's " + BuiltInRegistries.ENTITY_TYPE.getId(EntityType.MINECART));
            return BuiltInRegistries.ENTITY_TYPE.getId(ModEntities.GODZILLA.get()) == gameGodzilla ? "Godzilla's is as it was" : null;
        });
        server("Godzilla, King Ghidorah and the boat", level -> {
            place(level, ModEntities.GODZILLA.get(), -40.0);
            place(level, ModEntities.KING_GHIDORAH.get(), 45.0);
            place(level, ModEntities.SHINSEI_MARU.get(), 0.0);
        });
        camera("the three of them", new Vec3(0.5, -20.0, -110.5), new Vec3(0.0, -35.0, 0.0), 70);
        waitTicks(100);
        shot("replay_0_as_played");
        check("replay: all three are there as it's played", ReplayScenes::missing);
        waitTicks(100);
        leave();
        until("replay: it's been recorded", ReplayScenes::recorded, 1200);
        waitTicks(60);
        playBack("without the world's numbers", true);
        check("replay: without the world's numbers, they're not themselves (as was reported)", () -> {
            String gone = missing();
            log("replay: without the numbers: " + there());
            return gone == null ? "they're all there anyway" : null;
        });
        shot("replay_1_without_the_numbers");
        endReplay();
        playBack("with them", false);
        check("replay: Godzilla, King Ghidorah and the Shinsei Maru are in the replay", () -> {
            log("replay: with the numbers: " + there() + "; put in place " + RegistryNumbersPacket.applied + " times");
            return missing();
        });
        shot("replay_2_with_the_numbers");
        endReplay();
        check("replay: the game's own numbers are back after it", () -> {
            int now = BuiltInRegistries.ENTITY_TYPE.getId(ModEntities.GODZILLA.get());
            return now == gameGodzilla ? null : "Godzilla's is " + now + ", it was " + gameGodzilla;
        });
        fight();
    }

    /** Godzilla Minus Zero and King Ghidorah at each other for two minutes, recorded; then played back, fast, on and back. */
    private static void fight() {
        once("open it once more", () -> {
            Minecraft mc = Minecraft.getInstance();
            recordings = recordings().length;
            size = -1L;
            still = 0;
            mc.createWorldOpenFlows().loadLevel(new TitleScreen(), world);
        });
        until("replay fight: the world's open", ReplayScenes::playing, 1800);
        // (he may come down on the far side of Minus Zero: 8 chunks don't reach him there)
        once("seeing 14 chunks", () -> Minecraft.getInstance().options.renderDistance().set(14));
        waitTicks(60);
        commands("kill @e[type=!player]", "time set 6000");
        camera("the fight", new Vec3(0.5, -20.0, -110.5), new Vec3(0.0, -35.0, 0.0), 80);
        server("the two of them, at each other", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            zero.moveTo(-45.0, -60.0, 0.0, -90.0F, 0.0F);
            zero.setPersistenceRequired();
            zero.skipIntro();
            zero.setNoAi(true);         // (till King Ghidorah's down: he'd wander off out of view)
            level.addFreshEntity(zero);
            KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
            king.setPersistenceRequired();
            // (as he comes in the game: out of his storm, which is in the recording with him)
            com.npjt25.godzillaminusone.entity.KingGhidorahStormScript.summon(level, king, new Vec3(0.0, -60.0, 0.0), 45.0);
        });
        for (int i = 0; i < 16; i++) {
            waitTicks(200);
            once("how it goes", ReplayScenes::howItGoes);
            if (i == 3) {
                server("Minus Zero, at him", level -> level.getAllEntities().forEach(e -> {
                    if (e instanceof GodzillaMinusZeroEntity zero) {
                        zero.setNoAi(false);
                    }
                }));
            }
            if (i % 4 == 1) {
                shot("replay_3_fight_as_played_" + i);
            }
        }
        leave();
        until("replay fight: it's been recorded", ReplayScenes::recorded, 1800);
        waitTicks(60);
        playBack("the fight", false);
        shot("replay_4_fight_played_back");
        for (int i = 0; i < 6; i++) {
            waitTicks(100);
            once("how it goes", ReplayScenes::howItGoes);
        }
        once("four times as fast", () -> sender("setReplaySpeed", double.class, 4.0));
        for (int i = 0; i < 4; i++) {
            waitTicks(60);
            once("how it goes", ReplayScenes::howItGoes);
        }
        shot("replay_5_fight_four_times_as_fast");
        // (not on past the end of it: nothing's ticked there, this neither)
        once("as fast as it was", () -> sender("setReplaySpeed", double.class, 1.0));
        for (int to : new int[]{20000, 70000, 45000, 5000, 30000, 100000}) {
            once("to " + to / 1000 + " s", () -> {
                jump(to);
                sender("setReplaySpeed", double.class, 1.0);        // (it stands still where it's jumped to, else)
            });
            waitTicks(60);
            once("how it goes", ReplayScenes::howItGoes);
        }
        shot("replay_6_fight_jumped_about_in");
        check("replay fight: still playing, both of them in it", () -> find(KingGhidorahEntity.class) == null || find(GodzillaMinusZeroEntity.class) == null
                ? "only " + there() : null);
        endReplay();
        once("seeing 8 chunks again", () -> Minecraft.getInstance().options.renderDistance().set(8));
    }

    private static <T extends Entity> T find(Class<T> type) {
        return ShotsHarness.find(type);
    }

    private static Object handler() throws ReflectiveOperationException {
        Class<?> mod = Class.forName("com.replaymod.replay.ReplayModReplay");
        return mod.getMethod("getReplayHandler").invoke(mod.getField("instance").get(null));
    }

    private static void sender(String method, Class<?> type, Object value) {
        try {
            Object sender = handler().getClass().getMethod("getReplaySender").invoke(handler());
            Class.forName("com.replaymod.replay.ReplaySender").getMethod(method, type).invoke(sender, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void jump(int to) {
        try {
            handler().getClass().getMethod("doJump", int.class, boolean.class).invoke(handler(), to, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void howItGoes() {
        KingGhidorahEntity king = find(KingGhidorahEntity.class);
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        String time = "";
        try {
            if (handler() != null) {
                Object sender = handler().getClass().getMethod("getReplaySender").invoke(handler());
                time = " at " + Class.forName("com.replaymod.replay.ReplaySender").getMethod("currentTimeStamp").invoke(sender) + " ms";
            }
        } catch (ReflectiveOperationException e) {
            time = " (" + e + ")";
        }
        log("replay fight" + time + ": " + (king == null ? "no king" : "king " + king.getAction() + " " + king.blockPosition().toShortString())
                + ", " + (zero == null ? "no zero" : "zero " + zero.blockPosition().toShortString()) + "; " + there());
    }

    private static int gameGodzilla = -1;

    private static void place(ServerLevel level, EntityType<?> type, double x) {
        Entity entity = type.create(level);
        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setPersistenceRequired();
        }
        entity.moveTo(x, -60.0, 0.0, 180.0F, 0.0F);
        level.addFreshEntity(entity);
    }

    /** (Else it puts up a box as a world's left, and doesn't finish the recording till its "Done" is pressed.) */
    private static void saveWithoutAsking() {
        try {
            Class<?> mod = Class.forName("com.replaymod.core.ReplayMod");
            Object settings = mod.getMethod("getSettingsRegistry").invoke(mod.getField("instance").get(null));
            Class<?> key = Class.forName("com.replaymod.core.SettingsRegistry$SettingKey");
            Object rename = Class.forName("com.replaymod.recording.Setting").getField("RENAME_DIALOG").get(null);
            settings.getClass().getMethod("set", key, Object.class).invoke(settings, rename, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean playing() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && mc.hasSingleplayerServer();
    }

    /** Out to the title screen, as "Save and Quit to Title" does. */
    private static void leave() {
        once("camera back", () -> view(null, null));
        once("save and quit", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.level.disconnect();
            mc.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
            mc.setScreen(new TitleScreen());
        });
        until("replay: out of the world", () -> Minecraft.getInstance().level == null && !Minecraft.getInstance().hasSingleplayerServer(), 600);
        waitTicks(100); // (its recording's saved)
    }

    /** The world's numbers for the mod's three and the minecarts, the other way round. */
    private static void swap() {
        gameGodzilla = BuiltInRegistries.ENTITY_TYPE.getId(ModEntities.GODZILLA.get());
        try {
            CompoundTag root = NbtIo.readCompressed(levelDat);
            CompoundTag registries = root.getCompound("fml").getCompound("Registries");
            ListTag ids = registries.getCompound("minecraft:entity_type").getList("ids", Tag.TAG_COMPOUND);
            Map<String, CompoundTag> byName = new TreeMap<>();
            for (Tag tag : ids) {
                byName.put(((CompoundTag) tag).getString("K"), (CompoundTag) tag);
            }
            log("replay: the world has numbers for " + byName.size() + " kinds of creature and thing");
            for (Map.Entry<String, String> e : SWAPPED.entrySet()) {
                CompoundTag a = byName.get(e.getKey());
                CompoundTag b = byName.get(e.getValue());
                int number = a.getInt("V");
                a.putInt("V", b.getInt("V"));
                b.putInt("V", number);
            }
            NbtIo.writeCompressed(root, levelDat);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static File[] recordings() {
        File[] files = new File(Minecraft.getInstance().gameDirectory, "replay_recordings").listFiles((dir, name) -> name.endsWith(".mcpr"));
        return files != null ? files : new File[0];
    }

    private static long size = -1L;
    private static int still;

    /** Another recording's been written since the world was opened again, and it's stopped growing. */
    private static boolean recorded() {
        File[] files = recordings();
        if (files.length <= recordings) {
            return false;
        }
        long now = latest().length();
        still = now == size && now > 0 ? still + 1 : 0;
        size = now;
        return still > 40;
    }

    private static File latest() {
        return Stream.of(recordings()).max(Comparator.comparingLong(File::lastModified)).orElseThrow();
    }

    private static void playBack(String how, boolean ignoring) {
        once("play it back " + how, () -> {
            Screen screen = Minecraft.getInstance().screen;
            log("replay: playing back " + latest().getName() + ", " + latest().length() + " bytes, from "
                    + (screen != null ? screen.getClass().getName() : "no screen"));
            RegistryNumbersPacket.ignored = ignoring;
            try {
                Class<?> mod = Class.forName("com.replaymod.replay.ReplayModReplay");
                mod.getMethod("startReplay", File.class).invoke(mod.getField("instance").get(null), latest());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        until("replay: playing back " + how, () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && !mc.hasSingleplayerServer();
        }, 1200);
        // (they come a few seconds in; it goes on by itself from the start)
        waitTicks(60 + 160);
        once("where to look from", () -> {
            Vec3 eye = new Vec3(0.5, -20.0, -110.5);
            Entity camera = Minecraft.getInstance().player;
            try {
                camera.getClass().getMethod("setCameraPosition", double.class, double.class, double.class).invoke(camera, eye.x, eye.y, eye.z);
            } catch (ReflectiveOperationException e) {
                GodzillaMinusOne.LOGGER.warn("The replay's camera wouldn't move", e);
            }
            view(eye, new Vec3(0.0, -35.0, 0.0));
        });
        waitTicks(20);
    }

    private static void endReplay() {
        once("camera back", () -> view(null, null));
        once("out of the replay", () -> {
            try {
                Class<?> mod = Class.forName("com.replaymod.replay.ReplayModReplay");
                Object handler = mod.getMethod("getReplayHandler").invoke(mod.getField("instance").get(null));
                handler.getClass().getMethod("endReplay").invoke(handler);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            Minecraft.getInstance().setScreen(new TitleScreen());
        });
        until("replay: out of the replay", () -> Minecraft.getInstance().level == null, 600);
        waitTicks(40);
    }

    /** Which of the three the client doesn't have (null: it has them all). */
    private static String missing() {
        for (Class<? extends Entity> type : List.of(GodzillaEntity.class, KingGhidorahEntity.class, ShinseiMaruEntity.class)) {
            if (ShotsHarness.find(type) == null) {
                return "no " + type.getSimpleName() + ", only " + there();
            }
        }
        return null;
    }

    /** What the client has, and how many of each. */
    private static String there() {
        Map<ResourceLocation, Integer> out = new TreeMap<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                out.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), 1, Integer::sum);
            }
        }
        return out.toString();
    }

    private ReplayScenes() {
    }
}
