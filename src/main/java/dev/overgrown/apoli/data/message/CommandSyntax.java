package dev.overgrown.apoli.data.message;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public record CommandSyntax(String source, List<Part> parts, List<String> paths) {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern ARGUMENT_NAME = Pattern.compile("[a-z0-9_]+");

    public static final Codec<CommandSyntax> CODEC = Codec.STRING.comapFlatMap(CommandSyntax::read, CommandSyntax::source);

    public record Part(String name, @Nullable CommandArgument argument) {
        private String shown() {
            return argument == null ? name : "<" + name + ":" + argument.getSerializedName() + ">";
        }
    }

    public String path() {
        return paths.get(paths.size() - 1);
    }

    public boolean namesEntities() {
        for (Part part : parts) {
            if (part.argument() != null && part.argument().namesEntities()) return true;
        }
        return false;
    }

    private static DataResult<CommandSyntax> read(String source) {
        String text = source.strip();
        if (text.startsWith("/")) text = text.substring(1);
        if (text.isEmpty()) return DataResult.error(() -> "a command needs a name, such as \"my_pack:duel\"");

        List<Part> parts = new ArrayList<>();
        List<String> paths = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (String word : WHITESPACE.split(text)) {
            if (!parts.isEmpty() && parts.get(parts.size() - 1).argument() == CommandArgument.TEXT) {
                return problem(source, "a text argument takes the rest of the line, so nothing can follow it");
            }
            Part part = new Part(word, null);
            if (word.startsWith("<") && word.endsWith(">")) {
                if (parts.isEmpty()) return problem(source, "a command starts with its name, not with an argument");
                String inside = word.substring(1, word.length() - 1);
                int colon = inside.indexOf(':');
                String name = colon < 0 ? inside : inside.substring(0, colon);
                String type = colon < 0 ? inside : inside.substring(colon + 1);
                CommandArgument argument = CommandArgument.CODEC.byName(type);
                if (argument == null) return problem(source, "\"" + type + "\" is not an argument type. The types are " + types());
                if (!ARGUMENT_NAME.matcher(name).matches()) {
                    return problem(source, "\"" + name + "\" can't name an argument. Use a-z, 0-9 and _");
                }
                if (!names.add(name)) return problem(source, "two arguments are named \"" + name + "\"");
                part = new Part(name, argument);
            }
            parts.add(part);
            paths.add(paths.isEmpty() ? part.shown() : paths.get(paths.size() - 1) + " " + part.shown());
        }
        return DataResult.success(new CommandSyntax(source, List.copyOf(parts), List.copyOf(paths)));
    }

    private static DataResult<CommandSyntax> problem(String source, String reason) {
        return DataResult.error(() -> "the command \"" + source + "\" can't be read: " + reason);
    }

    private static String types() {
        return Arrays.stream(CommandArgument.values()).map(CommandArgument::getSerializedName).collect(Collectors.joining(", "));
    }
}
