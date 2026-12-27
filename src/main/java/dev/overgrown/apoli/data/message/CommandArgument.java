package dev.overgrown.apoli.data.message;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.overgrown.apoli.strings.Strs;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.function.Supplier;

public enum CommandArgument implements StringRepresentable {
    PLAYER("player", EntityArgument::player, (context, name) -> List.of(EntityArgument.getPlayer(context, name))),
    PLAYERS("players", EntityArgument::players, EntityArgument::getPlayers),
    ENTITY("entity", EntityArgument::entity, (context, name) -> List.of(EntityArgument.getEntity(context, name))),
    ENTITIES("entities", EntityArgument::entities, EntityArgument::getEntities),
    WORD("word", StringArgumentType::word, StringArgumentType::getString),
    STRING("string", StringArgumentType::string, StringArgumentType::getString),
    TEXT("text", StringArgumentType::greedyString, StringArgumentType::getString),
    INTEGER("integer", IntegerArgumentType::integer, (context, name) -> (double) IntegerArgumentType.getInteger(context, name)),
    NUMBER("number", DoubleArgumentType::doubleArg, DoubleArgumentType::getDouble),
    BOOLEAN("boolean", BoolArgumentType::bool, (context, name) -> Strs.bool(BoolArgumentType.getBool(context, name))),
    IDENTIFIER("identifier", ResourceLocationArgument::id, (context, name) -> ResourceLocationArgument.getId(context, name).toString());

    public static final StringRepresentable.EnumCodec<CommandArgument> CODEC =
        StringRepresentable.fromEnum(CommandArgument::values);

    @FunctionalInterface
    private interface Reader {
        Object read(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException;
    }

    private final String name;
    private final Supplier<ArgumentType<?>> type;
    private final Reader reader;

    CommandArgument(String name, Supplier<ArgumentType<?>> type, Reader reader) {
        this.name = name;
        this.type = type;
        this.reader = reader;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public ArgumentType<?> type() {
        return type.get();
    }

    public Object read(CommandContext<CommandSourceStack> context, String argument) throws CommandSyntaxException {
        return reader.read(context, argument);
    }

    public boolean namesPlayers() {
        return this == PLAYER || this == PLAYERS;
    }

    public boolean namesEntities() {
        return namesPlayers() || this == ENTITY || this == ENTITIES;
    }
}
