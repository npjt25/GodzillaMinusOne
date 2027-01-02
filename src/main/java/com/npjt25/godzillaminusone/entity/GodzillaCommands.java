package com.npjt25.godzillaminusone.entity;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Playing as Godzilla (Walkers / ReMorphed: entity.PlayerGodzilla), his moves as commands, for whoever runs them (any
 * player: they're the same moves as his keys, with the same waits and recharge):
 *
 * <ul>
 *   <li>{@code /godzilla tailwhip}, {@code scratch}, {@code bite}, {@code roar}, {@code breath} (his atomic breath; as
 *       Godzilla Minus Zero, his with its second blast);</li>
 *   <li>{@code /godzilla tailstrike}: Minus Zero's tail strike (only as him).</li>
 * </ul>
 * {@code /godzilla display} (operators): the nearest Minus Zero does his underwater intimidation display at whoever runs
 * it, or they're told what's in the way of it.
 * And playing as King Ghidorah (entity.PlayerGhidorah): {@code /kingghidorah bite}, {@code stomp}, {@code tailwhip},
 * {@code roar}, {@code beam} (his gravity beams), {@code lift}.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GodzillaCommands {
    private static final String KEY = "commands." + GodzillaMinusOne.MODID + ".godzilla.";

    /** Each command's word, and the move it makes. */
    private static final Object[][] MOVES = {
            {"tailwhip", PlayerGodzilla.Move.TAIL_WHIP}, {"scratch", PlayerGodzilla.Move.SCRATCH}, {"bite", PlayerGodzilla.Move.BITE},
            {"roar", PlayerGodzilla.Move.ROAR}, {"breath", PlayerGodzilla.Move.ATOMIC_BREATH}, {"tailstrike", PlayerGodzilla.Move.TAIL_STRIKE},
            {"fullpower", PlayerGodzilla.Move.FULL_POWER}, {"stomp", PlayerGodzilla.Move.STOMP},
            {"roar2", PlayerGodzilla.Move.ROAR_2}, {"roar3", PlayerGodzilla.Move.ROAR_3}};

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("godzilla");
        for (Object[] entry : MOVES) {
            PlayerGodzilla.Move move = (PlayerGodzilla.Move) entry[1];
            root.then(Commands.literal((String) entry[0]).executes(context -> use(context.getSource(), move)));
        }
        root.then(Commands.literal("display").requires(s -> s.hasPermission(2)).executes(context -> display(context.getSource())));
        event.getDispatcher().register(root);
        LiteralArgumentBuilder<CommandSourceStack> ghidorah = Commands.literal("kingghidorah");
        for (Object[] entry : GHIDORAH_MOVES) {
            PlayerGhidorah.Move move = (PlayerGhidorah.Move) entry[1];
            ghidorah.then(Commands.literal((String) entry[0]).executes(context -> useGhidorah(context.getSource(), move)));
        }
        event.getDispatcher().register(ghidorah);
    }

    /** Playing as King Ghidorah: each command's word, and his move it makes. */
    private static final Object[][] GHIDORAH_MOVES = {
            {"bite", PlayerGhidorah.Move.BITE}, {"stomp", PlayerGhidorah.Move.STOMP}, {"tailwhip", PlayerGhidorah.Move.TAIL_WHIP},
            {"roar", PlayerGhidorah.Move.ROAR}, {"beam", PlayerGhidorah.Move.GRAVITY_BEAM}, {"lift", PlayerGhidorah.Move.LIFT},
            {"breath", PlayerGhidorah.Move.ATOMIC_BREATH}};

    private static int useGhidorah(CommandSourceStack source, PlayerGhidorah.Move move) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!PlayerGhidorah.isGhidorah(player)) {
            source.sendFailure(Component.translatable(KEY + "not_ghidorah"));
            return 0;
        }
        if (move == PlayerGhidorah.Move.ATOMIC_BREATH && !PlayerGhidorah.isGGhidorah(player)) {
            source.sendFailure(Component.translatable(KEY + "not_g_ghidorah"));
            return 0;
        }
        if (!PlayerGhidorah.use(player, move)) {
            boolean recharging = move == PlayerGhidorah.Move.GRAVITY_BEAM && PlayerGhidorah.beamCooldown(player) > 0
                    || move == PlayerGhidorah.Move.LIFT && PlayerGhidorah.liftCooldown(player) > 0
                    || move == PlayerGhidorah.Move.ATOMIC_BREATH && (PlayerGhidorah.breathCooldown(player) > 0 || !player.onGround());
            if (!recharging && move != PlayerGhidorah.Move.LIFT) {
                source.sendFailure(Component.translatable(KEY + "busy")); // (recharging, or nothing to lift: it says so itself)
            }
            return 0;
        }
        return 1;
    }

    private static int display(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        GodzillaMinusZeroEntity zero = player.serverLevel().getEntitiesOfClass(GodzillaMinusZeroEntity.class, player.getBoundingBox().inflate(300.0))
                .stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        String why = zero == null ? "display_nobody" : zero.displayNow(player);
        if (why != null) {
            source.sendFailure(Component.translatable(KEY + why));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(KEY + "display"), false);
        return 1;
    }

    private static int use(CommandSourceStack source, PlayerGodzilla.Move move) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!PlayerGodzilla.isGodzilla(player)) {
            source.sendFailure(Component.translatable(KEY + "not_godzilla"));
            return 0;
        }
        if (move == PlayerGodzilla.Move.TAIL_STRIKE && !PlayerGodzilla.canTailStrike(player)
                || move == PlayerGodzilla.Move.FULL_POWER && !PlayerGodzilla.canFullPower(player)
                || move == PlayerGodzilla.Move.ROAR_3 && !PlayerGodzilla.canRoarVariants(player)
                || move == PlayerGodzilla.Move.ROAR_2 && !PlayerGodzilla.canRoar2(player)) {
            source.sendFailure(Component.translatable(KEY + "minus_zero_only"));
            return 0;
        }
        if (!PlayerGodzilla.use(player, move)) {
            if ((move != PlayerGodzilla.Move.ATOMIC_BREATH || PlayerGodzilla.breathCooldown(player) <= 0)
                    && (move != PlayerGodzilla.Move.FULL_POWER || PlayerGodzilla.fullPowerCooldown(player) <= 0)) {
                source.sendFailure(Component.translatable(KEY + "busy")); // (the breath's recharge time it shows itself)
            }
            return 0;
        }
        return 1;
    }

    private GodzillaCommands() {
    }
}
