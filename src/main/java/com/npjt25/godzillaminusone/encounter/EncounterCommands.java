package com.npjt25.godzillaminusone.encounter;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Peace;
import com.npjt25.godzillaminusone.entity.EmilyChaseController;
import com.npjt25.godzillaminusone.entity.EmilyChasePlan;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GhidorahMeteor;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.RivalSceneController;
import com.npjt25.godzillaminusone.entity.RivalSceneScript;
import com.npjt25.godzillaminusone.entity.TakaoEncounterController;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPhase;
import com.npjt25.godzillaminusone.item.MonsterRadarItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * The admin commands (operators: permission level 2) for filming and for running encounters by hand, under
 * {@code /godzilla} beside its moves (entity.GodzillaCommands):
 *
 * <ul>
 *   <li>{@code encounter start ocean|village|coastal|investigation [player] [minus_one|minus_zero]}, {@code stop},
 *       {@code pause}, {@code resume}, {@code status}, {@code history}, {@code resetcooldown};</li>
 *   <li>{@code behavior set <state> [godzillas]}, {@code behavior reset [godzillas]};</li>
 *   <li>{@code settlement register <name> <radius> [center]}, {@code remove <name>}, {@code list};</li>
 *   <li>{@code cinematic enable|disable|warning|approach|investigate|withdraw};</li>
 *   <li>{@code animation preview <move> [godzillas]} (it plays out, hurting and breaking nothing), {@code animation stop};</li>
 *   <li>{@code debug encounter|animation|behavior|radar}; {@code preset survival|horror|cinematic|performance};</li>
 *   <li>{@code ghidorah meteor summon [pos]|land|dormant|awaken|breakout|reveal|roar|takeoff|status},
 *       {@code ghidorah village nearest|target <name>|fly|invade}, {@code ghidorah encounter pause|resume|status|reset},
 *       {@code ghidorah cinematic enable|disable};</li>
 *   <li>King Ghidorah and his storm (StormCommands): {@code ghidorah entrance|replay},
 *       {@code ghidorah storm start|stop|fadein|fadeout|persistent true|false}, {@code ghidorah lightning},
 *       {@code ghidorah village search|travel|attack|raid}, {@code ghidorah phase <phase>}, {@code ghidorah debug};</li>
 *   <li>{@code emily start|go|stop|status|report [ticks]|simulate [distance]}: Godzilla Minus Zero after an Emily, for trying
 *       it out (entity.EmilyChaseController);</li>
 *   <li>{@code takao start|stop|reset|status|debug|phase <phase>|testroar <1|2|3>}: Godzilla Minus One's battle with the
 *       Takao, without the mine (entity.TakaoEncounterController).</li>
 * </ul>
 * Without a selector, a Godzilla command is for the nearest Godzilla within 512 blocks.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EncounterCommands {
    private static final double NEAR = 512.0;

    private static final SuggestionProvider<CommandSourceStack> BEHAVIORS = (c, b) -> SharedSuggestionProvider.suggest(
            Arrays.stream(KaijuBehavior.values()).map(KaijuBehavior::id), b);
    private static final SuggestionProvider<CommandSourceStack> MOVES = (c, b) -> SharedSuggestionProvider.suggest(
            Arrays.asList(GodzillaEntity.PREVIEWS), b);
    private static final SuggestionProvider<CommandSourceStack> SETTLEMENTS = (c, b) -> SharedSuggestionProvider.suggest(
            Settlements.get(c.getSource().getServer()).all().stream().map(s -> s.name), b);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("godzilla");
        root.then(encounter(admin("encounter")));
        root.then(admin("behavior")
                .then(Commands.literal("set").then(Commands.argument("state", StringArgumentType.word()).suggests(BEHAVIORS)
                        .executes(c -> behavior(c, StringArgumentType.getString(c, "state"), null))
                        .then(Commands.argument("godzillas", EntityArgument.entities())
                                .executes(c -> behavior(c, StringArgumentType.getString(c, "state"), EntityArgument.getEntities(c, "godzillas"))))))
                .then(Commands.literal("reset").executes(c -> behavior(c, null, null))
                        .then(Commands.argument("godzillas", EntityArgument.entities())
                                .executes(c -> behavior(c, null, EntityArgument.getEntities(c, "godzillas"))))));
        root.then(admin("settlement")
                .then(Commands.literal("register").then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("radius", IntegerArgumentType.integer(8, 1024))
                                .executes(c -> register(c, BlockPos.containing(c.getSource().getPosition())))
                                .then(Commands.argument("center", BlockPosArgument.blockPos())
                                        .executes(c -> register(c, BlockPosArgument.getLoadedBlockPos(c, "center")))))))
                .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word()).suggests(SETTLEMENTS)
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "name");
                            boolean gone = Settlements.get(c.getSource().getServer()).remove(name);
                            return reply(c, gone, gone ? "Settlement '" + name + "' removed." : "No settlement '" + name + "'.");
                        })))
                .then(Commands.literal("list").executes(EncounterCommands::listSettlements)));
        root.then(admin("cinematic")
                .then(Commands.literal("enable").executes(c -> cinematic(c, true)))
                .then(Commands.literal("disable").executes(c -> cinematic(c, false)))
                .then(Commands.literal("warning").executes(c -> stage(c, EncounterData.Stage.WARNING)))
                .then(Commands.literal("approach").executes(c -> stage(c, EncounterData.Stage.APPROACHING)))
                .then(Commands.literal("investigate").executes(c -> stage(c, EncounterData.Stage.INVESTIGATION)))
                .then(Commands.literal("withdraw").executes(c -> stage(c, EncounterData.Stage.WITHDRAWAL))));
        root.then(admin("animation")
                .then(Commands.literal("preview").then(Commands.argument("move", StringArgumentType.word()).suggests(MOVES)
                        .executes(c -> preview(c, StringArgumentType.getString(c, "move"), null))
                        .then(Commands.argument("godzillas", EntityArgument.entities())
                                .executes(c -> preview(c, StringArgumentType.getString(c, "move"), EntityArgument.getEntities(c, "godzillas"))))))
                .then(Commands.literal("stop").executes(c -> stopPreview(c, null))
                        .then(Commands.argument("godzillas", EntityArgument.entities())
                                .executes(c -> stopPreview(c, EntityArgument.getEntities(c, "godzillas"))))));
        root.then(admin("debug")
                .then(Commands.literal("encounter").executes(EncounterCommands::status))
                .then(Commands.literal("animation").executes(c -> debugGodzilla(c, false)))
                .then(Commands.literal("behavior").executes(c -> debugGodzilla(c, true)))
                .then(Commands.literal("radar").executes(EncounterCommands::debugRadar)));
        LiteralArgumentBuilder<CommandSourceStack> preset = admin("preset");
        for (Config.Preset p : Config.Preset.values()) {
            if (p != Config.Preset.CUSTOM) {
                preset.then(Commands.literal(p.name().toLowerCase(Locale.ROOT)).executes(c -> {
                    Presets.apply(p);
                    return reply(c, true, "Preset " + p.name().toLowerCase(Locale.ROOT) + " applied.");
                }));
            }
        }
        root.then(preset);
        root.then(admin("ghidorah").then(meteor()).then(StormCommands.village(village())).then(ghidorahEncounter())
                .then(StormCommands.entrance()).then(StormCommands.replay()).then(StormCommands.storm()).then(StormCommands.lightning())
                .then(StormCommands.phase()).then(StormCommands.debug())
                .then(Commands.literal("cinematic")
                        .then(Commands.literal("enable").executes(c -> meteorCinematic(c, true)))
                        .then(Commands.literal("disable").executes(c -> meteorCinematic(c, false)))));
        root.then(emily());
        root.then(takao());
        root.then(rivals("firstcontact", RivalSceneScript.Kind.FIRST_CONTACT));
        root.then(rivals("roundone", RivalSceneScript.Kind.ROUND_ONE));
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> admin(String word) {
        return Commands.literal(word).requires(s -> s.hasPermission(2));
    }

    static final String PEACEFUL = "The world is on Peaceful, so none of the monsters can come. Set the difficulty to Easy or higher.";

    private static int reply(CommandContext<CommandSourceStack> c, boolean ok, String text) {
        if (ok) {
            c.getSource().sendSuccess(() -> Component.literal(text), true);
            return 1;
        }
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    // ------------------------------------------------------------------ encounters

    private static LiteralArgumentBuilder<CommandSourceStack> encounter(LiteralArgumentBuilder<CommandSourceStack> node) {
        LiteralArgumentBuilder<CommandSourceStack> start = Commands.literal("start");
        for (EncounterData.Type type : EncounterData.Type.values()) {
            start.then(Commands.literal(type.id()).executes(c -> start(c, type, null, null))
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(c -> start(c, type, EntityArgument.getPlayer(c, "player"), null))
                            .then(Commands.literal("minus_one").executes(c -> start(c, type, EntityArgument.getPlayer(c, "player"), false)))
                            .then(Commands.literal("minus_zero").executes(c -> start(c, type, EntityArgument.getPlayer(c, "player"), true)))));
        }
        return node.then(start)
                .then(Commands.literal("stop").executes(EncounterCommands::stop))
                .then(Commands.literal("pause").executes(c -> pause(c, true)))
                .then(Commands.literal("resume").executes(c -> pause(c, false)))
                .then(Commands.literal("status").executes(EncounterCommands::status))
                .then(Commands.literal("history").executes(EncounterCommands::history))
                .then(Commands.literal("resetcooldown").executes(EncounterCommands::resetCooldown));
    }

    private static int start(CommandContext<CommandSourceStack> c, EncounterData.Type type, @Nullable ServerPlayer player,
                             @Nullable Boolean minusZero) {
        ServerLevel level = c.getSource().getLevel();
        if (Peace.in(level)) {
            return reply(c, false, PEACEFUL);
        }
        ServerPlayer who = player != null ? player : c.getSource().getPlayer();
        BlockPos at = BlockPos.containing(c.getSource().getPosition());
        EncounterData.Active a = KaijuEncounterManager.start(level, type, who, at, false, minusZero);
        return reply(c, a != null, a != null ? "Encounter (" + type.id() + ") started" + (a.settlement != null ? " at " + a.settlement : "")
                + ": " + (a.minusZero ? "Godzilla Minus Zero" : "Godzilla Minus One") + "."
                : "Nowhere suits a " + type.id() + " encounter here.");
    }

    private static List<EncounterData.Active> active(CommandContext<CommandSourceStack> c) {
        return EncounterData.get(c.getSource().getServer()).active(c.getSource().getLevel().dimension().location());
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        EncounterData data = EncounterData.get(level.getServer());
        List<EncounterData.Active> list = active(c);
        StringBuilder out = new StringBuilder();
        out.append("Natural encounters ").append(Config.NATURAL_ENCOUNTERS.get() ? "on" : "off")
                .append(data.cinematic ? " (cinematic mode: none come by themselves)" : "")
                .append("; next natural in ").append(minutes(level, data.nextNatural))
                .append(", next at sea in ").append(minutes(level, data.nextOcean)).append('.');
        if (list.isEmpty()) {
            out.append("\nNo encounter under way here.");
        }
        for (EncounterData.Active a : list) {
            GodzillaEntity g = KaijuEncounterManager.kaiju(level, a);
            out.append("\n").append(a.type.id()).append(": ").append(a.stage.id())
                    .append(a.type == EncounterData.Type.OCEAN ? " (" + a.ocean.id() + ")" : "")
                    .append(a.paused ? " [paused]" : "").append(", ").append(a.stageTicks / 20).append(" s into it")
                    .append(a.stageLength > 0 ? " of " + a.stageLength / 20 : "").append("; ")
                    .append(a.minusZero ? "Minus Zero" : "Minus One").append(' ')
                    .append(g == null ? "(not loaded, about " + (int) a.vx + " " + (int) a.vz + ")"
                            : "at " + (int) g.getX() + " " + (int) g.getY() + " " + (int) g.getZ() + ", " + g.personality().describe())
                    .append(a.settlement != null ? "; settlement " + a.settlement : "")
                    .append("; ").append(a.participants.size()).append(" player(s)");
        }
        String text = out.toString();
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static String minutes(ServerLevel level, long when) {
        long left = when - level.getGameTime();
        return left <= 0 ? "no time (it's free to come)" : (left / 1200L) + " min";
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        List<EncounterData.Active> list = new ArrayList<>(active(c));
        for (EncounterData.Active a : list) {
            KaijuEncounterManager.stop(c.getSource().getLevel(), a);
        }
        return reply(c, !list.isEmpty(), list.isEmpty() ? "No encounter under way here." : "Encounter stopped.");
    }

    private static int pause(CommandContext<CommandSourceStack> c, boolean paused) {
        List<EncounterData.Active> list = active(c);
        for (EncounterData.Active a : list) {
            a.paused = paused;
        }
        EncounterData.get(c.getSource().getServer()).setDirty();
        return reply(c, !list.isEmpty(), list.isEmpty() ? "No encounter under way here." : paused ? "Encounter paused." : "Encounter resumed.");
    }

    private static int history(CommandContext<CommandSourceStack> c) {
        List<EncounterData.Entry> h = EncounterData.get(c.getSource().getServer()).history();
        StringBuilder out = new StringBuilder(h.size() + " encounter(s) remembered");
        for (int i = Math.max(0, h.size() - 10); i < h.size(); i++) {
            EncounterData.Entry e = h.get(i);
            out.append("\n- ").append(e.kaiju()).append(", ").append(e.type().id()).append(e.natural() ? "" : " (by hand)")
                    .append(" at ").append(e.pos().getX()).append(' ').append(e.pos().getZ())
                    .append(e.settlement() != null ? " (" + e.settlement() + ")" : "").append(", ").append(e.ticks() / 20).append(" s, ")
                    .append(e.outcome()).append(", ").append(e.participants().size()).append(" player(s)");
        }
        String text = out.toString();
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int resetCooldown(CommandContext<CommandSourceStack> c) {
        EncounterData data = EncounterData.get(c.getSource().getServer());
        data.nextNatural = 0L;
        data.nextOcean = 0L;
        data.setDirty();
        Settlements settlements = Settlements.get(c.getSource().getServer());
        for (Settlements.Settlement s : settlements.all()) {
            settlements.invaded(s, Long.MIN_VALUE);
        }
        return reply(c, true, "Encounter cooldowns reset.");
    }

    // ------------------------------------------------------------------ behaviour, settlements, cinematic

    private static List<GodzillaEntity> godzillas(CommandContext<CommandSourceStack> c, @Nullable Collection<? extends Entity> chosen) {
        List<GodzillaEntity> out = new ArrayList<>();
        if (chosen != null) {
            for (Entity e : chosen) {
                if (e instanceof GodzillaEntity g) {
                    out.add(g);
                }
            }
            return out;
        }
        Vec3 at = c.getSource().getPosition();
        GodzillaEntity best = null;
        for (GodzillaEntity g : c.getSource().getLevel().getEntitiesOfClass(GodzillaEntity.class, new AABB(at, at).inflate(NEAR))) {
            if (best == null || g.distanceToSqr(at) < best.distanceToSqr(at)) {
                best = g;
            }
        }
        if (best != null) {
            out.add(best);
        }
        return out;
    }

    private static int behavior(CommandContext<CommandSourceStack> c, @Nullable String state, @Nullable Collection<? extends Entity> chosen) {
        KaijuBehavior b = null;
        if (state != null) {
            try {
                b = KaijuBehavior.byId(state);
            } catch (IllegalArgumentException e) {
                return reply(c, false, "No behaviour '" + state + "' (calm, curious, alert, territorial, intimidating, stalking, "
                        + "aggressive, enraged, exhausted, retreating, dormant).");
            }
        }
        List<GodzillaEntity> list = godzillas(c, chosen);
        for (GodzillaEntity g : list) {
            if (b == null) {
                g.personality().release();
            } else {
                g.personality().force(b);
            }
        }
        return reply(c, !list.isEmpty(), list.isEmpty() ? "No Godzilla near." : (b == null ? "Behaviour back to his own" : "Behaviour set to "
                + b.id()) + " (" + list.size() + ").");
    }

    private static int register(CommandContext<CommandSourceStack> c, BlockPos center) {
        String name = StringArgumentType.getString(c, "name");
        int radius = IntegerArgumentType.getInteger(c, "radius");
        boolean ok = Settlements.get(c.getSource().getServer()).register(name, c.getSource().getLevel(), center, radius);
        return reply(c, ok, ok ? "Settlement '" + name + "' registered at " + center.getX() + " " + center.getY() + " " + center.getZ()
                + ", " + radius + " blocks round." : "A settlement's name is letters, digits, - and _ only.");
    }

    private static int listSettlements(CommandContext<CommandSourceStack> c) {
        List<Settlements.Settlement> all = Settlements.get(c.getSource().getServer()).all();
        StringBuilder out = new StringBuilder(all.size() + " registered settlement(s)");
        for (Settlements.Settlement s : all) {
            out.append("\n- ").append(s.name).append(": ").append(s.center.getX()).append(' ').append(s.center.getY()).append(' ')
                    .append(s.center.getZ()).append(" (").append(s.dimension).append("), ").append(s.radius).append(" blocks");
        }
        String text = out.toString();
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int cinematic(CommandContext<CommandSourceStack> c, boolean on) {
        EncounterData data = EncounterData.get(c.getSource().getServer());
        data.cinematic = on;
        data.setDirty();
        return reply(c, true, on ? "Cinematic mode on: no natural encounters; run each stage by command." : "Cinematic mode off.");
    }

    /** Its encounter here on to {@code stage} (if there's none, an investigation for whoever ran it, begun there). */
    private static int stage(CommandContext<CommandSourceStack> c, EncounterData.Stage stage) {
        ServerLevel level = c.getSource().getLevel();
        if (Peace.in(level)) {
            return reply(c, false, PEACEFUL);
        }
        List<EncounterData.Active> list = active(c);
        EncounterData.Active a = list.isEmpty() ? null : list.get(0);
        if (a == null) {
            a = KaijuEncounterManager.start(level, EncounterData.Type.INVESTIGATION, c.getSource().getPlayer(),
                    BlockPos.containing(c.getSource().getPosition()), false, null);
            if (a == null) {
                return reply(c, false, "No encounter under way, and none could begin here.");
            }
        }
        KaijuEncounterManager.jump(level, a, stage);
        return reply(c, true, "Encounter on to " + stage.id() + ".");
    }

    // ------------------------------------------------------------------ previews and debugging

    private static int preview(CommandContext<CommandSourceStack> c, String move, @Nullable Collection<? extends Entity> chosen) {
        List<GodzillaEntity> list = godzillas(c, chosen);
        if (list.isEmpty()) {
            return reply(c, false, "No Godzilla near.");
        }
        int ok = 0;
        String why = null;
        for (GodzillaEntity g : list) {
            String r = g.preview(move.toLowerCase(Locale.ROOT));
            if (r == null) {
                ok++;
            } else {
                why = switch (r) {
                    case "minus_zero_only" -> "'" + move + "' is Godzilla Minus Zero's alone.";
                    case "not_ready" -> "He can't now (asleep, down, swimming, or being carried).";
                    default -> "No move '" + move + "' (" + String.join(", ", GodzillaEntity.PREVIEWS) + ").";
                };
            }
        }
        return reply(c, ok > 0, ok > 0 ? "Previewing " + move + " (" + ok + "): nothing's hurt or broken by it." : why);
    }

    private static int stopPreview(CommandContext<CommandSourceStack> c, @Nullable Collection<? extends Entity> chosen) {
        List<GodzillaEntity> list = godzillas(c, chosen);
        for (GodzillaEntity g : list) {
            g.stopActions();
        }
        return reply(c, !list.isEmpty(), list.isEmpty() ? "No Godzilla near." : "Stopped (" + list.size() + ").");
    }

    private static int debugGodzilla(CommandContext<CommandSourceStack> c, boolean behavior) {
        List<GodzillaEntity> list = godzillas(c, null);
        if (list.isEmpty()) {
            return reply(c, false, "No Godzilla near.");
        }
        GodzillaEntity g = list.get(0);
        String text = behavior ? g.getName().getString() + ": " + g.personality().describe()
                : g.getName().getString() + ": charge " + g.getChargeTicks() + " ticks, previewing " + g.isHarmless()
                + ", charging " + g.isCharging() + ", health " + Math.round(g.getHealth()) + "/" + Math.round(g.getMaxHealth());
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int debugRadar(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        Vec3 at = c.getSource().getPosition();
        List<KaijuEncounterManager.Signal> signals = new ArrayList<>(KaijuEncounterManager.signals(level));
        signals.sort((a, b) -> Double.compare(a.pos().distanceToSqr(at), b.pos().distanceToSqr(at)));
        StringBuilder out = new StringBuilder(signals.size() + " signal(s)");
        for (int i = 0; i < Math.min(8, signals.size()); i++) {
            KaijuEncounterManager.Signal s = signals.get(i);
            out.append("\n- ").append(s.name() == null ? "unidentified" : s.name()).append(", ")
                    .append(Math.round(s.pos().distanceTo(at))).append(" blocks").append(s.underwater() ? ", submerged" : "")
                    .append(s.interference() ? ", interference" : "");
        }
        String text = out.toString();
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    // ------------------------------------------------------------------ Ghidorah's meteor

    @Nullable
    private static GhidorahMeteor.Meteor latest(CommandContext<CommandSourceStack> c) {
        return GhidorahMeteor.get(c.getSource().getServer()).latest(c.getSource().getLevel());
    }

    private interface MeteorStep {
        boolean run(ServerLevel level, GhidorahMeteor.Meteor m) throws CommandSyntaxException;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> step(String word, String done, MeteorStep step) {
        return Commands.literal(word).executes(c -> {
            GhidorahMeteor.Meteor m = latest(c);
            if (m == null) {
                return reply(c, false, "There's no Ghidorah meteor in this dimension (/godzilla ghidorah meteor summon).");
            }
            boolean ok = step.run(c.getSource().getLevel(), m);
            return reply(c, ok, ok ? done + " (now " + m.stage.name().toLowerCase(Locale.ROOT) + ")."
                    : "It can't from here (it's " + m.stage.name().toLowerCase(Locale.ROOT) + ", or its ground isn't loaded).");
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> meteor() {
        return Commands.literal("meteor")
                .then(Commands.literal("summon").executes(c -> summon(c, c.getSource().getPosition()))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> summon(c, Vec3.atBottomCenterOf(BlockPosArgument.getBlockPos(c, "pos"))))))
                .then(step("land", "It's down", (l, m) -> {
                    GhidorahMeteor.land(l, m);
                    return true;
                }))
                .then(step("dormant", "It's down and asleep", GhidorahMeteor::dormant))
                .then(step("awaken", "He's waking", (l, m) -> GhidorahMeteor.awaken(l, m, null)))
                .then(step("breakout", "He's breaking out", (l, m) -> GhidorahMeteor.jump(l, m, GhidorahMeteor.Stage.BREAKOUT)))
                .then(step("reveal", "He's out", (l, m) -> GhidorahMeteor.jump(l, m, GhidorahMeteor.Stage.REVEAL)))
                .then(step("roar", "He roars", (l, m) -> GhidorahMeteor.jump(l, m, GhidorahMeteor.Stage.ROARING)))
                .then(step("takeoff", "He takes off", (l, m) -> GhidorahMeteor.jump(l, m, GhidorahMeteor.Stage.TAKEOFF)))
                .then(Commands.literal("status").executes(EncounterCommands::meteorStatus));
    }

    private static int summon(CommandContext<CommandSourceStack> c, Vec3 at) {
        if (Peace.in(c.getSource().getLevel())) {
            return reply(c, false, PEACEFUL);
        }
        GhidorahMeteor.Meteor m = GhidorahMeteor.summon(c.getSource().getLevel(), at, c.getSource().getPlayer(), null, null);
        return reply(c, true, "Ghidorah's meteor is coming down at " + m.origin.getX() + " " + m.origin.getZ() + ".");
    }

    private static int meteorStatus(CommandContext<CommandSourceStack> c) {
        GhidorahMeteor data = GhidorahMeteor.get(c.getSource().getServer());
        String text = data.status(c.getSource().getLevel());
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> village() {
        return Commands.literal("village")
                .then(step("nearest", "He'll go to the nearest", (l, m) -> {
                    GhidorahMeteor.chooseVillage(l, m, null);
                    m.villageChosen = true;
                    return m.village != null;
                }))
                .then(Commands.literal("target").then(Commands.argument("name", StringArgumentType.word()).suggests(SETTLEMENTS).executes(c -> {
                    GhidorahMeteor.Meteor m = latest(c);
                    Settlements.Settlement s = Settlements.get(c.getSource().getServer()).find(StringArgumentType.getString(c, "name"));
                    if (m == null || s == null) {
                        return reply(c, false, m == null ? "There's no Ghidorah meteor in this dimension." : "No such settlement.");
                    }
                    GhidorahMeteor.target(m, s.center, s.name);
                    return reply(c, true, "He'll go to " + s.name + ".");
                })))
                .then(step("fly", "He's flying there", GhidorahMeteor::fly))
                .then(step("invade", "His invasion begins", GhidorahMeteor::invade));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> ghidorahEncounter() {
        return Commands.literal("encounter")
                .then(Commands.literal("pause").executes(c -> {
                    GhidorahMeteor.get(c.getSource().getServer()).setPaused(true);
                    return reply(c, true, "Ghidorah's meteor paused: nothing moves on but by command.");
                }))
                .then(Commands.literal("resume").executes(c -> {
                    GhidorahMeteor.get(c.getSource().getServer()).setPaused(false);
                    return reply(c, true, "Ghidorah's meteor resumed.");
                }))
                .then(Commands.literal("status").executes(EncounterCommands::meteorStatus))
                .then(Commands.literal("reset").executes(c -> {
                    GhidorahMeteor.get(c.getSource().getServer()).reset();
                    return reply(c, true, "Ghidorah's meteors forgotten (their rock stays where it is).");
                }));
    }

    // ------------------------------------------------------------------ Godzilla Minus Zero and King Ghidorah's scenes

    /**
     * {@code start} (the nearest Minus Zero and the King Ghidorah nearest him, whether or not they've had it), {@code stop} (each his
     * own master again), {@code reset} (they can have it again) and {@code debug} (how it stands, every second, till it's given again).
     */
    private static LiteralArgumentBuilder<CommandSourceStack> rivals(String word, RivalSceneScript.Kind kind) {
        return admin(word)
                .then(Commands.literal("start").executes(c -> pair(c, (zero, king) -> {
                    List<String> why = new ArrayList<>();
                    return RivalSceneController.start(c.getSource().getLevel(), kind, zero, king, why) != null
                            ? reply(c, true, "It's begun (" + kind.id() + "): " + Math.round(zero.distanceTo(king)) + " blocks apart.") : reply(c, false, String.join(" ", why));
                })))
                .then(Commands.literal("stop").executes(c -> pair(c, (zero, king) -> {
                    RivalSceneController now = RivalSceneController.of(zero);
                    if (now == null || now.kind() != kind) {
                        return reply(c, false, "They're not in it.");
                    }
                    now.stop("stopped by a command");
                    return reply(c, true, "Stopped: they're themselves again.");
                })))
                .then(Commands.literal("reset").executes(c -> pair(c, (zero, king) -> {
                    RivalSceneController.reset(kind, zero, king);
                    return reply(c, true, "They can have it again.");
                })))
                .then(Commands.literal("debug").executes(c -> pair(c, (zero, king) -> {
                    RivalSceneController now = RivalSceneController.of(zero);
                    if (now == null || now.kind() != kind) {
                        return reply(c, false, "They're not in it.");
                    }
                    now.status().forEach(line -> reply(c, true, line));
                    return reply(c, true, now.debug(c.getSource().getPlayerOrException()) ? "You'll be told all about it every second." : "No more of that.");
                })));
    }

    private interface Pair {
        int with(GodzillaMinusZeroEntity zero, KingGhidorahEntity king) throws CommandSyntaxException;
    }

    /** The nearest Minus Zero to whoever's asking, and the King Ghidorah nearest him (not G-Ghidorah). */
    private static int pair(CommandContext<CommandSourceStack> c, Pair then) throws CommandSyntaxException {
        Vec3 at = c.getSource().getPosition();
        GodzillaMinusZeroEntity zero = null;
        for (GodzillaMinusZeroEntity z : c.getSource().getLevel().getEntitiesOfClass(GodzillaMinusZeroEntity.class, new AABB(at, at).inflate(NEAR), LivingEntity::isAlive)) {
            if (zero == null || z.distanceToSqr(at) < zero.distanceToSqr(at)) {
                zero = z;
            }
        }
        if (zero == null) {
            return reply(c, false, "No Godzilla Minus Zero near.");
        }
        KingGhidorahEntity king = null;
        for (KingGhidorahEntity k : c.getSource().getLevel().getEntitiesOfClass(KingGhidorahEntity.class, zero.getBoundingBox().inflate(400.0),
                k -> k.isAlive() && !(k instanceof GGhidorahEntity))) {
            if (king == null || k.distanceToSqr(zero) < king.distanceToSqr(zero)) {
                king = k;
            }
        }
        return king == null ? reply(c, false, "No King Ghidorah near him.") : then.with(zero, king);
    }

    // ------------------------------------------------------------------ Godzilla Minus One and the Takao

    private static final SuggestionProvider<CommandSourceStack> PHASES = (c, b) -> SharedSuggestionProvider.suggest(
            Arrays.stream(TakaoEncounterPhase.values()).filter(TakaoEncounterPhase::scripted).map(TakaoEncounterPhase::id), b);

    /**
     * {@code start} (the nearest Minus One straight into it, no mine needed: he has to be in deep, open water), {@code stop}
     * (she's gone, he's himself), {@code reset} (that, and he can have it again), {@code status}, {@code debug} (the status every
     * second, till it's given again), {@code phase <phase>} (from the beginning of that one, everything before it done) and
     * {@code testroar <1|2|3>} (that roar of the three alone, as it is in it).
     */
    private static LiteralArgumentBuilder<CommandSourceStack> takao() {
        return admin("takao")
                .then(Commands.literal("start").executes(c -> battle(c, null, null)))
                .then(Commands.literal("stop").executes(c -> battleOver(c, false)))
                .then(Commands.literal("reset").executes(c -> battleOver(c, true)))
                .then(Commands.literal("status").executes(c -> {
                    TakaoEncounterController battle = battleNear(c);
                    if (battle == null) {
                        return reply(c, false, "He's in no battle with the Takao, nor about to be.");
                    }
                    battle.status().forEach(line -> reply(c, true, line));
                    return 1;
                }))
                .then(Commands.literal("debug").executes(c -> {
                    TakaoEncounterController battle = battleNear(c);
                    if (battle == null) {
                        return reply(c, false, "He's in no battle with the Takao, nor about to be.");
                    }
                    return reply(c, true, battle.debug(c.getSource().getPlayerOrException()) ? "You'll be told all about it every second." : "No more of that.");
                }))
                .then(Commands.literal("phase").then(Commands.argument("phase", StringArgumentType.word()).suggests(PHASES).executes(c -> {
                    TakaoEncounterPhase phase = TakaoEncounterPhase.byId(StringArgumentType.getString(c, "phase"));
                    return phase == null || !phase.scripted() ? reply(c, false, "No such phase.") : battle(c, phase, null);
                })))
                .then(Commands.literal("testroar").then(Commands.argument("roar", IntegerArgumentType.integer(1, 3)).executes(c ->
                        switch (IntegerArgumentType.getInteger(c, "roar")) {
                            case 1 -> battle(c, TakaoEncounterPhase.INTERRUPTED_ROAR, TakaoEncounterPhase.TAKAO_BOMBARDMENT);
                            case 2 -> battle(c, TakaoEncounterPhase.BOARDING_ROAR, TakaoEncounterPhase.BRIDGE_DESTRUCTION);
                            default -> battle(c, TakaoEncounterPhase.FINAL_ROAR, TakaoEncounterPhase.RETREAT);
                        })));
    }

    @Nullable
    private static GodzillaEntity nearestMinusOne(CommandContext<CommandSourceStack> c) {
        Vec3 at = c.getSource().getPosition();
        GodzillaEntity best = null;
        for (GodzillaEntity g : c.getSource().getLevel().getEntitiesOfClass(GodzillaEntity.class, new AABB(at, at).inflate(NEAR), TakaoEncounterController::canHave)) {
            if (best == null || g.distanceToSqr(at) < best.distanceToSqr(at)) {
                best = g;
            }
        }
        return best;
    }

    @Nullable
    private static TakaoEncounterController battleNear(CommandContext<CommandSourceStack> c) {
        GodzillaEntity him = nearestMinusOne(c);
        return him == null ? null : TakaoEncounterController.of(him);
    }

    private static int battle(CommandContext<CommandSourceStack> c, @Nullable TakaoEncounterPhase from, @Nullable TakaoEncounterPhase till) {
        GodzillaEntity him = nearestMinusOne(c);
        if (him == null) {
            return reply(c, false, "No Godzilla Minus One near.");
        }
        if (Double.isNaN(TakaoEncounterController.surface(him.level(), him.position()))) {
            return reply(c, false, "He has to be out in deep, open water for it.");
        }
        TakaoEncounterController battle = TakaoEncounterController.start(c.getSource().getLevel(), him, from, till, c.getSource());
        return reply(c, true, battle.battle() == null ? "Looking for open water she can come through..."
                : "From " + (from == null ? "the beginning" : from.id()) + (till == null ? "." : " till " + till.id() + "."));
    }

    private static int battleOver(CommandContext<CommandSourceStack> c, boolean again) {
        GodzillaEntity him = nearestMinusOne(c);
        if (him == null) {
            return reply(c, false, "No Godzilla Minus One near.");
        }
        TakaoEncounterController battle = TakaoEncounterController.of(him);
        if (battle != null) {
            battle.stop("stopped by a command");
        }
        if (again) {
            TakaoEncounterController.reset(him);
            return reply(c, true, "He can have his battle with the Takao again.");
        }
        return reply(c, battle != null, battle != null ? "Stopped: she's gone, and he's himself again." : "He's in no battle with the Takao.");
    }

    // ------------------------------------------------------------------ Godzilla Minus Zero after an Emily

    /**
     * For the mod's developers: {@code start} (the nearest Minus Zero lies in wait for the nearest Emily, whatever the radar's
     * range and however lately he's been after one; someone has to be aboard), {@code go} (she sets off by herself, full power),
     * {@code stop}, {@code status}, {@code report [ticks]} (the last chase, a line every so many ticks, in the server's log) and
     * {@code simulate [distance]} (one worked out on paper from the config as it is).
     */
    private static LiteralArgumentBuilder<CommandSourceStack> emily() {
        return admin("emily")
                .then(Commands.literal("start").executes(EncounterCommands::chaseStart))
                .then(Commands.literal("go").executes(c -> {
                    EmilyEntity plane = nearestEmily(c);
                    if (plane == null) {
                        return reply(c, false, "No Emily near.");
                    }
                    plane.autopilot(true, false, 0.0, 0.0);
                    return reply(c, true, "She's off.");
                }))
                .then(Commands.literal("stop").executes(c -> {
                    EmilyChaseController chase = EmilyChaseController.last(c.getSource().getLevel());
                    if (chase == null || chase.isOver()) {
                        return reply(c, false, "No chase to stop.");
                    }
                    chase.stop();
                    return reply(c, true, "Chase stopped.");
                }))
                .then(Commands.literal("status").executes(c -> {
                    EmilyChaseController chase = EmilyChaseController.last(c.getSource().getLevel());
                    if (chase == null) {
                        return reply(c, false, "There's been no chase in this world since it was loaded.");
                    }
                    return reply(c, true, String.format(Locale.ROOT, "%s, tick %d, %.1f blocks/s, %.1f blocks behind her: %s", chase.state(), chase.elapsed(),
                            chase.speed(), chase.gap(), chase.result()));
                }))
                .then(Commands.literal("report").executes(c -> chaseReport(c, 20))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 200)).executes(c -> chaseReport(c, IntegerArgumentType.getInteger(c, "ticks")))))
                .then(Commands.literal("simulate").executes(c -> chaseSimulate(c, Config.EMILY_CHASE_START_GAP.get().intValue()))
                        .then(Commands.argument("distance", IntegerArgumentType.integer(2, 100))
                                .executes(c -> chaseSimulate(c, IntegerArgumentType.getInteger(c, "distance")))));
    }

    @Nullable
    private static EmilyEntity nearestEmily(CommandContext<CommandSourceStack> c) {
        if (c.getSource().getEntity() != null && c.getSource().getEntity().getVehicle() instanceof EmilyEntity plane) {
            return plane;
        }
        Vec3 at = c.getSource().getPosition();
        EmilyEntity best = null;
        for (EmilyEntity plane : c.getSource().getLevel().getEntitiesOfClass(EmilyEntity.class, new AABB(at, at).inflate(NEAR))) {
            if (best == null || plane.distanceToSqr(at) < best.distanceToSqr(at)) {
                best = plane;
            }
        }
        return best;
    }

    private static int chaseStart(CommandContext<CommandSourceStack> c) {
        EmilyEntity plane = nearestEmily(c);
        if (plane == null || !plane.isCrewed() || !plane.isOnWater()) {
            return reply(c, false, "No Emily near, on the water with a player aboard.");
        }
        if (plane.chase() != null) {
            return reply(c, false, "There's one after her already: " + plane.chase().state() + ".");
        }
        GodzillaMinusZeroEntity best = null;
        for (GodzillaMinusZeroEntity zero : c.getSource().getLevel().getEntitiesOfClass(GodzillaMinusZeroEntity.class,
                new AABB(plane.position(), plane.position()).inflate(NEAR * 2.0))) {
            if (zero.chase() == null && (best == null || zero.distanceToSqr(plane) < best.distanceToSqr(plane))) {
                best = zero;
            }
        }
        if (best == null) {
            return reply(c, false, "No Godzilla Minus Zero near.");
        }
        best.forgetChase();
        EmilyChaseController.begin(c.getSource().getLevel(), best, plane, true);
        return reply(c, true, "He's off to lie in wait for her.");
    }

    private static int chaseReport(CommandContext<CommandSourceStack> c, int every) {
        EmilyChaseController chase = EmilyChaseController.last(c.getSource().getLevel());
        if (chase == null) {
            return reply(c, false, "There's been no chase in this world since it was loaded.");
        }
        GodzillaMinusOne.LOGGER.info("Emily chase:\n{}", chase.report(every));
        return reply(c, true, chase.state() + ": " + chase.result() + " (all of it is in the server's log)");
    }

    private static int chaseSimulate(CommandContext<CommandSourceStack> c, int distance) {
        EmilyChasePlan.Timeline times = EmilyChaseController.times();
        EmilyChasePlan plan = EmilyChasePlan.solve(new EmilyFlight(), EmilyChaseController.hers(times), times, distance,
                Config.EMILY_CHASE_FOLLOW_GAP.get(), GodzillaMinusZeroEntity.SCALE,
                Config.EMILY_CHASE_CLEARANCE.get(), Config.EMILY_CHASE_SPEED.get());
        EmilyChasePlan.Run run = plan.simulate(new EmilyFlight(), distance, t -> true, true);
        GodzillaMinusOne.LOGGER.info("Emily chase, on paper, from {} blocks, full power held:\n{}", distance, plan.report(run, 20));
        return reply(c, true, String.format(Locale.ROOT, "From %d blocks, full power held: his top speed %.1f blocks/s, she's off the water at %.2f s; %s (all of it is in the server's log)",
                distance, plan.speed * 20.0, run.takeoff() / 20.0,
                run.caught() < 0 ? String.format(Locale.ROOT, "away, %.2f blocks from his jaws", run.clearance()) : String.format(Locale.ROOT, "caught at %.2f s", run.caught() / 20.0)));
    }

    private static int meteorCinematic(CommandContext<CommandSourceStack> c, boolean on) {
        GhidorahMeteor.get(c.getSource().getServer()).setCinematic(on);
        return reply(c, true, on ? "Ghidorah's meteor: only a command wakes him." : "Ghidorah's meteor: a player coming near wakes him.");
    }

    private EncounterCommands() {
    }
}
