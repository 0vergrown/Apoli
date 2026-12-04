package dev.overgrown.apoli.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.overgrown.apoli.compat.FakePlayers;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.dev.DevMode;
import dev.overgrown.apoli.macros.MacroReport;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ApoliDevModeCommand {

    private ApoliDevModeCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("apoli:dev_mode")
            .requires(ApoliPermissions.require("apoli.command.dev_mode", 2))
            .executes(ctx -> toggle(ctx, List.of(ctx.getSource().getPlayerOrException())))
            .then(Commands.argument("targets", EntityArgument.players())
                .executes(ctx -> toggle(ctx, EntityArgument.getPlayers(ctx, "targets"))));
        if (ModCompat.CARPET) {
            root.then(Commands.literal("bots").executes(ApoliDevModeCommand::toggleBots));
        }
        dispatcher.register(root);
    }

    private static int toggle(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets)
        throws CommandSyntaxException {
        ServerPlayer by = ctx.getSource().getPlayer();
        int changed = 0;
        for (ServerPlayer player : targets) {
            tell(ctx.getSource(), player, DevMode.toggle(player, by));
            changed++;
        }
        int total = changed;
        ctx.getSource().sendSuccess(() ->
            Component.literal("Toggled Apoli developer mode for " + total + " player(s)"), true);
        return changed;
    }

    private static int toggleBots(CommandContext<CommandSourceStack> ctx) {
        List<ServerPlayer> bots = new ArrayList<>();
        boolean allOn = true;
        for (ServerPlayer player : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            if (!FakePlayers.isCarpetBot(player)) continue;
            bots.add(player);
            allOn &= DevMode.isEnabled(player);
        }
        if (bots.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("There are no Carpet bots on the server."));
            return 0;
        }
        ServerPlayer by = ctx.getSource().getPlayer();
        boolean enable = !allOn;
        for (ServerPlayer bot : bots) {
            if (DevMode.isEnabled(bot) != enable) DevMode.toggle(bot, by);
        }
        int total = bots.size();
        ctx.getSource().sendSuccess(() -> Component.literal("Apoli developer mode " + (enable ? "on" : "off")
            + " for " + total + " Carpet bot(s)"), true);
        return total;
    }

    private static void tell(CommandSourceStack source, ServerPlayer player, boolean enabled) {
        ChatFormatting color = enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY;
        if (FakePlayers.isBot(player)) {
            source.sendSystemMessage(Component.literal("Apoli developer mode " + (enabled ? "on" : "off")
                + " for " + player.getName().getString()).withStyle(color));
            return;
        }
        player.sendSystemMessage(Component.literal("Apoli developer mode " + (enabled ? "on" : "off")).withStyle(color));
        if (enabled) {
            for (Component line : MacroReport.latest().lines()) player.sendSystemMessage(line);
            for (Component line : dev.overgrown.apoli.loader.LoadProblems.lines(false)) player.sendSystemMessage(line);
        }
    }
}
