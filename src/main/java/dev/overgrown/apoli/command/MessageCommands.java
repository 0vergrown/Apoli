package dev.overgrown.apoli.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.expr.ExprParser;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.data.message.CommandSyntax;
import dev.overgrown.apoli.data.message.MessageFilter;
import dev.overgrown.apoli.loader.LoadProblems;
import dev.overgrown.apoli.mixin.command.CommandsAccessor;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.builtin.ActionOnSendingMessagePower;
import dev.overgrown.apoli.strings.StringChat;
import dev.overgrown.apoli.strings.Strs;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.execution.ExecutionContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class MessageCommands {
    private static final int REFRESH_INTERVAL = 20;

    private static final Map<UUID, List<ActionOnSendingMessagePower.Config>> SHOWN = new HashMap<>();
    private static boolean installed;

    private MessageCommands() {}

    private static final class Branch {
        private final CommandSyntax.Part part;
        private final String path;
        private final ResourceLocation power;
        private final List<CommandSyntax.Part> arguments;
        private final Map<String, Branch> next = new LinkedHashMap<>();
        private boolean ends;
        private boolean picky;

        private Branch(CommandSyntax.Part part, String path, ResourceLocation power, @Nullable Branch before) {
            this.part = part;
            this.path = path;
            this.power = power;
            this.arguments = new ArrayList<>(before == null ? List.of() : before.arguments);
            if (part.argument() != null) this.arguments.add(part);
        }
    }

    public static void init() {
        ExprParser.registerIdFunction("argument", (id, args, name, at) -> new ExprVars.ResolvedVar(
            (entity, container, level, value) -> Strs.number(StringChat.argument(id.getPath())), false));
    }

    public static void install(MinecraftServer server) {
        Map<String, Branch> roots = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Power> power : new TreeMap<>(ApoliPowers.view()).entrySet()) {
            if (!(power.getValue().config() instanceof ActionOnSendingMessagePower.Config config)) continue;
            for (MessageFilter filter : config.filters()) {
                for (CommandSyntax command : filter.commands()) grow(roots, command, filter, power.getKey());
            }
        }
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
        for (Branch root : roots.values()) {
            if (dispatcher.getRoot().getChild(root.path) == null) {
                dispatcher.register((LiteralArgumentBuilder<CommandSourceStack>) node(root));
            } else {
                LoadProblems.warn("power", root.power, null, "/" + root.path + " already belongs to Minecraft or a mod, "
                    + "so the power can't add it. Put a namespace in front, such as my_pack:" + root.path);
            }
        }
        installed = !roots.isEmpty();
    }

    public static void tick(MinecraftServer server) {
        if (!installed && SHOWN.isEmpty() || server.getTickCount() % REFRESH_INTERVAL != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            List<ActionOnSendingMessagePower.Config> powers = powers(player, MessageFilter::isCommand);
            if (powers.equals(SHOWN.getOrDefault(player.getUUID(), List.of()))) continue;
            if (powers.isEmpty()) SHOWN.remove(player.getUUID());
            else SHOWN.put(player.getUUID(), powers);
            server.getCommands().sendCommands(player);
        }
    }

    public static void forget(UUID player) {
        SHOWN.remove(player);
    }

    public static void clear() {
        SHOWN.clear();
        installed = false;
    }

    private static void grow(Map<String, Branch> roots, CommandSyntax command, MessageFilter filter, ResourceLocation power) {
        Map<String, Branch> level = roots;
        Branch branch = null;
        for (int i = 0; i < command.parts().size(); i++) {
            CommandSyntax.Part part = command.parts().get(i);
            Branch known = level.get(part.name());
            if (known == null) {
                known = new Branch(part, command.paths().get(i), power, branch);
                level.put(part.name(), known);
            } else if (known.part.argument() != part.argument()) {
                LoadProblems.warn("power", power, null, "the command /" + command.path() + " was left out, because "
                    + known.power + " already uses the name \"" + part.name() + "\" for something else at that spot");
                return;
            }
            known.picky |= filter.biEntityCondition().isPresent();
            branch = known;
            level = known.next;
        }
        branch.ends = true;
    }

    private static ArgumentBuilder<CommandSourceStack, ?> node(Branch branch) {
        ArgumentBuilder<CommandSourceStack, ?> node = branch.part.argument() == null
            ? Commands.literal(branch.part.name())
            : argument(branch);
        node.requires(source -> source.getEntity() == null
            || !powers(source.getEntity(), filter -> filter.leadsThrough(branch.path)).isEmpty());
        if (branch.ends) node.executes(context -> run(context, branch));
        for (Branch next : branch.next.values()) node.then(node(next));
        return node;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ?> argument(Branch branch) {
        RequiredArgumentBuilder<CommandSourceStack, ?> node = Commands.argument(branch.part.name(), branch.part.argument().type());
        if (branch.picky && branch.part.argument().namesEntities()) {
            node.suggests((context, suggestions) -> suggest(context, suggestions, branch));
        }
        return node;
    }

    private static CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context,
                                                          SuggestionsBuilder suggestions, Branch branch) {
        Entity sender = context.getSource().getEntity();
        List<MessageFilter> filters = new ArrayList<>();
        for (ActionOnSendingMessagePower.Config power : powers(sender, filter -> filter.leadsThrough(branch.path))) {
            for (MessageFilter filter : power.filters()) {
                if (filter.leadsThrough(branch.path)) filters.add(filter);
            }
        }
        List<String> names = new ArrayList<>();
        for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
            for (MessageFilter filter : filters) {
                if (!filter.concerns(sender, player)) continue;
                names.add(player.getGameProfile().getName());
                break;
            }
        }
        return SharedSuggestionProvider.suggest(names, suggestions);
    }

    private static int run(CommandContext<CommandSourceStack> context, Branch branch) throws CommandSyntaxException {
        Entity sender = context.getSource().getEntityOrException();
        List<ActionOnSendingMessagePower.Config> powers = powers(sender, filter -> filter.endsAt(branch.path));
        if (powers.isEmpty()) throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create();
        powers.sort(Comparator.comparingInt(ActionOnSendingMessagePower.Config::priority).reversed());
        String typed = context.getRange().get(context.getInput());
        Map<String, Object> values = new HashMap<>();
        Set<Entity> named = new LinkedHashSet<>();
        boolean players = true;
        for (CommandSyntax.Part part : branch.arguments) {
            Object value = part.argument().read(context, part.name());
            if (value instanceof Collection<?> entities) {
                for (Object entity : entities) named.add((Entity) entity);
                players &= part.argument().namesPlayers();
                value = entities.stream().map(entity -> ((Entity) entity).getName().getString()).collect(Collectors.joining(", "));
            }
            values.put(part.name(), value);
        }

        ThreadLocal<ExecutionContext<CommandSourceStack>> execution = CommandsAccessor.apoli$getCurrentExecution();
        ExecutionContext<CommandSourceStack> outer = execution.get();
        execution.set(null);
        boolean ran;
        try {
            ran = StringChat.with(typed, values, () -> act(sender, powers, branch.path, named, typed));
        } catch (Throwable t) {
            Apoli.LOGGER.error("[Apoli] The command \"{}\" of {} failed.", typed, sender.getName().getString(), t);
            context.getSource().sendFailure(Component.translatable("command.failed"));
            return 0;
        } finally {
            execution.set(outer);
        }
        if (!ran) throw (players ? EntityArgument.NO_PLAYERS_FOUND : EntityArgument.NO_ENTITIES_FOUND).create();
        return 1;
    }

    private static boolean act(Entity sender, List<ActionOnSendingMessagePower.Config> powers, String path,
                               Set<Entity> named, String typed) {
        boolean ran = false;
        for (ActionOnSendingMessagePower.Config power : powers) {
            List<ActionOnSendingMessagePower.Match> matched = new ArrayList<>(1);
            for (MessageFilter filter : power.filters()) {
                if (!filter.endsAt(path)) continue;
                List<Entity> targets = filter.concerned(sender, named);
                if (targets.isEmpty() && !named.isEmpty()) continue;
                matched.add(new ActionOnSendingMessagePower.Match(filter, targets));
            }
            if (matched.isEmpty()) continue;
            ran = true;
            boolean attributed = PowerCause.tracking()
                && PowerCause.push(sender, PowerLookup.idOf(sender, ApoliIds.ACTION_ON_SENDING_MESSAGE, power));
            try {
                ActionOnSendingMessagePower.act(power, new EntityCtx(sender, sender.level()), matched, typed);
            } finally {
                if (attributed) PowerCause.pop();
            }
        }
        return ran;
    }

    private static List<ActionOnSendingMessagePower.Config> powers(@Nullable Entity sender,
                                                                   Predicate<MessageFilter> wanted) {
        List<ActionOnSendingMessagePower.Config> found = new ArrayList<>();
        for (ActionOnSendingMessagePower.Config power : PowerLookup.active(sender, ApoliIds.ACTION_ON_SENDING_MESSAGE,
            ActionOnSendingMessagePower.Config.class)) {
            for (MessageFilter filter : power.filters()) {
                if (!wanted.test(filter)) continue;
                found.add(power);
                break;
            }
        }
        return found;
    }
}
