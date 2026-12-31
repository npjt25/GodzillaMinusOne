package com.npjt25.godzillaminusone.encounter;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.entity.Peace;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStormScript;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.storm.KingGhidorahStormController;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormDebug;
import com.npjt25.godzillaminusone.storm.StormPhase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * King Ghidorah and his storm by hand, for filming and for trying it out ({@code /godzilla ghidorah ...}, operators only; all of
 * it for the nearest King Ghidorah within 512 blocks): {@code entrance}, {@code replay}, {@code storm start|stop|fadein|fadeout},
 * {@code storm persistent true|false}, {@code lightning}, {@code village search|travel|attack|raid}, {@code phase <phase>},
 * {@code debug}.
 */
final class StormCommands {
    static LiteralArgumentBuilder<CommandSourceStack> entrance() {
        return Commands.literal("entrance").executes(c -> {
            KingGhidorahEntity king = king(c);
            return king != null && king.stormScript().entering()
                    ? reply(c, false, "He's on his way in already ('replay' begins it again).") : enter(c, king);
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> replay() {
        return Commands.literal("replay").executes(c -> enter(c, king(c)));
    }

    /** From the very start: a new storm, whatever's left of the old one gone. Nobody near to have it: a new King Ghidorah. */
    private static int enter(CommandContext<CommandSourceStack> c, @Nullable KingGhidorahEntity king) {
        ServerLevel level = c.getSource().getLevel();
        Vec3 at = c.getSource().getPosition();
        if (Peace.in(level)) {
            return reply(c, false, EncounterCommands.PEACEFUL);
        }
        if (!KingGhidorahStormController.skyFor(level)) {
            return reply(c, false, "There's no sky here for a storm.");
        }
        boolean one = king != null;
        if (king == null) {
            king = ModEntities.KING_GHIDORAH.get().create(level);
            if (king == null) {
                return 0;
            }
            king.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            king.enterNow();
            king.setHealth(king.getMaxHealth());
            level.addFreshEntity(king);
        } else if (king.isTransformingToG()) {
            return reply(c, false, "He's turning into G-Ghidorah.");
        }
        king.stormScript().replay(level, at);
        Vec3 down = king.stormScript().landsAt();
        return reply(c, true, (one ? "King Ghidorah's entrance, from the start" : "King Ghidorah's entrance begins") + ": the storm's gathering over you; he'll land at "
                + Math.round(down.x) + ", " + Math.round(down.y) + ", " + Math.round(down.z) + ".");
    }

    static LiteralArgumentBuilder<CommandSourceStack> storm() {
        return Commands.literal("storm")
                .then(Commands.literal("start").executes(c -> storm(c, true, true)))
                .then(Commands.literal("fadein").executes(c -> storm(c, true, false)))
                .then(Commands.literal("stop").executes(c -> storm(c, false, true)))
                .then(Commands.literal("fadeout").executes(c -> storm(c, false, false)))
                .then(Commands.literal("persistent")
                        .executes(c -> reply(c, true, "His storm " + (Config.STORM_PERSISTENT.get() ? "stays" : "doesn't stay") + " after his entrance."))
                        .then(Commands.literal("true").executes(c -> persistent(c, true)))
                        .then(Commands.literal("false").executes(c -> persistent(c, false))));
    }

    private static int storm(CommandContext<CommandSourceStack> c, boolean come, boolean atOnce) {
        ServerLevel level = c.getSource().getLevel();
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity king = king(c);
        if (come) {
            if (king == null) {
                return reply(c, false, "No King Ghidorah within 512 blocks to have a storm.");
            }
            if (!KingGhidorahStormController.skyFor(level)) {
                return reply(c, false, "There's no sky here for a storm.");
            }
            if (!Config.STORM_PERSISTENT.get()) {
                return reply(c, false, "His storm isn't to stay (it would go again at once): '/godzilla ghidorah storm persistent true' first.");
            }
            if (!atOnce) {
                storms.remove(king.getUUID());      // (from nothing, to be watched coming)
            }
            Storm s = storms.gather(level, king, king.getX(), king.getZ());
            if (atOnce) {
                storms.makeWhole(level, s);
            }
            king.stormScript().makeStormy(false);
            return reply(c, true, atOnce ? "His storm's there." : "His storm's gathering.");
        }
        Storm s = king != null ? storms.of(king.getUUID()) : null;
        s = s != null ? s : StormDebug.nearestStorm(level, c.getSource().getPosition());
        if (s == null || !atOnce && s.isGoing()) {
            return reply(c, false, s == null ? "There's no storm here." : "It's fading away already.");
        }
        if (s.owner != null && level.getEntity(s.owner) instanceof KingGhidorahEntity his) {
            his.stormScript().letStormGo();
        }
        if (atOnce) {
            storms.remove(s);
        } else {
            storms.dismiss(level, s);
        }
        return reply(c, true, atOnce ? "The storm's gone." : "The storm's fading away.");
    }

    private static int persistent(CommandContext<CommandSourceStack> c, boolean on) {
        Config.STORM_PERSISTENT.set(on);
        Config.SPEC.save();
        return reply(c, true, on ? "His storm stays over him after his entrance: it gathers again over any that had one."
                : "His storm goes: he's coming down out of it, if he's in it, and it's fading away. He flies between villages in plain sight.");
    }

    static LiteralArgumentBuilder<CommandSourceStack> lightning() {
        return Commands.literal("lightning").executes(c -> {
            ServerLevel level = c.getSource().getLevel();
            Storm s = StormDebug.nearestStorm(level, c.getSource().getPosition());
            if (s == null) {
                return reply(c, false, "There's no storm here.");
            }
            KingGhidorahEntity king = s.owner != null && level.getEntity(s.owner) instanceof KingGhidorahEntity k ? k : null;
            KingGhidorahStormController.get(level).bolts(level, s, king, level.getGameTime());
            return reply(c, true, "Lightning.");
        });
    }

    /** His own, beside those of Ghidorah's meteor. */
    static LiteralArgumentBuilder<CommandSourceStack> village(LiteralArgumentBuilder<CommandSourceStack> node) {
        return node
                .then(Commands.literal("search").executes(c -> of(c, (level, king) -> {
                    BlockPos at = king.findVillage(level);
                    return at == null ? "!There's no village he hasn't destroyed within " + Config.KING_GHIDORAH_VILLAGE_SEARCH.get() + " blocks of him."
                            : "The nearest village is " + where(king, at) + ".";
                })))
                .then(Commands.literal("travel").executes(c -> of(c, (level, king) -> {
                    BlockPos at = king.goToVillage(level);
                    return at == null ? "!There's no village he hasn't destroyed within " + Config.KING_GHIDORAH_VILLAGE_SEARCH.get() + " blocks of him."
                            : "He's leaving for " + where(king, at) + (king.stormScript().travelsInside() ? ", in his storm." : ", in plain sight.");
                })))
                .then(Commands.literal("attack").executes(c -> of(c, (level, king) -> {
                    BlockPos at = king.attackVillage(level);
                    return at == null ? "!There's no village he hasn't destroyed within " + Config.KING_GHIDORAH_VILLAGE_SEARCH.get() + " blocks of him."
                            : "He's going for " + where(king, at) + ".";
                })))
                .then(Commands.literal("raid").executes(c -> of(c, (level, king) ->
                        king.raidNow(level) ? "Up he goes, over the village." : "!He has to be on foot in a village he's destroying ('village attack'), with nobody to fight.")));
    }

    private static String where(KingGhidorahEntity king, BlockPos at) {
        return at.getX() + ", " + at.getZ() + " (" + Math.round(Math.hypot(at.getX() - king.getX(), at.getZ() - king.getZ())) + " blocks from him)";
    }

    static LiteralArgumentBuilder<CommandSourceStack> phase() {
        return Commands.literal("phase").then(Commands.argument("phase", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(KingGhidorahStormScript.PHASES.stream().map(p -> p.name().toLowerCase(Locale.ROOT)), b))
                .executes(c -> {
                    StormPhase phase = StormPhase.of(StringArgumentType.getString(c, "phase"));
                    if (!KingGhidorahStormScript.PHASES.contains(phase)) {
                        return reply(c, false, "That's not a phase to go to.");
                    }
                    return of(c, (level, king) -> {
                        String no = king.stormScript().jump(level, phase, c.getSource().getPosition());
                        return no != null ? "!" + no : "On to " + phase.name().toLowerCase(Locale.ROOT).replace('_', ' ') + ".";
                    });
                }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> debug() {
        return Commands.literal("debug").executes(c -> {
            if (c.getSource().getPlayer() != null) {
                return reply(c, true, StormDebug.toggle(c.getSource().getPlayer()) ? "The storm's readout is on ('debug' again: off)." : "The storm's readout is off.");
            }
            String text = String.join("\n", StormDebug.lines(c.getSource().getLevel(), c.getSource().getPosition()));
            c.getSource().sendSuccess(() -> Component.literal(text), false);
            return 1;
        });
    }

    // ------------------------------------------------------------------

    private interface Does {
        /** What to say of it; beginning with "!": it couldn't be done, and why. */
        String does(ServerLevel level, KingGhidorahEntity king) throws CommandSyntaxException;
    }

    private static int of(CommandContext<CommandSourceStack> c, Does does) throws CommandSyntaxException {
        KingGhidorahEntity king = king(c);
        if (king == null) {
            return reply(c, false, "No King Ghidorah within 512 blocks.");
        }
        if (king.isTransformingToG()) {
            return reply(c, false, "He's turning into G-Ghidorah.");
        }
        String said = does.does(c.getSource().getLevel(), king);
        return said.startsWith("!") ? reply(c, false, said.substring(1)) : reply(c, true, said);
    }

    @Nullable
    private static KingGhidorahEntity king(CommandContext<CommandSourceStack> c) {
        return StormDebug.nearestKing(c.getSource().getLevel(), c.getSource().getPosition());
    }

    private static int reply(CommandContext<CommandSourceStack> c, boolean ok, String text) {
        if (ok) {
            c.getSource().sendSuccess(() -> Component.literal(text), true);
            return 1;
        }
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private StormCommands() {
    }
}
