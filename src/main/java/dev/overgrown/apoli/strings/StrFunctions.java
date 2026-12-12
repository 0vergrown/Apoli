package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StrFunctions {
    private static final Map<String, Def> FUNCTIONS = new HashMap<>();

    private StrFunctions() {}

    @FunctionalInterface
    public interface StrFn {
        Object apply(StrNode[] args, @Nullable Entity entity, @Nullable Level level);
    }

    public record Def(String name, int minArgs, int maxArgs, boolean numericTwin, StrFn fn) {}

    public static void register(String name, int minArgs, int maxArgs, StrFn fn) {
        FUNCTIONS.put(name, new Def(name, minArgs, maxArgs, false, fn));
    }

    private static void registerTwin(String name, int minArgs, int maxArgs, StrFn fn) {
        FUNCTIONS.put(name, new Def(name, minArgs, maxArgs, true, fn));
    }

    public static @Nullable Def get(String name) {
        return FUNCTIONS.get(name);
    }

    public static Object arg(StrNode[] args, int i, @Nullable Entity entity, @Nullable Level level) {
        return args[i].eval(entity, level);
    }

    public static String text(StrNode[] args, int i, @Nullable Entity entity, @Nullable Level level) {
        return Strs.plain(args[i].eval(entity, level));
    }

    public static double num(StrNode[] args, int i, @Nullable Entity entity, @Nullable Level level) {
        return Strs.number(args[i].eval(entity, level));
    }

    private static int clampIndex(double value, int length) {
        int index = (int) Math.floor(value);
        if (index < 0) index += length;
        return Math.max(0, Math.min(length, index));
    }

    private static double bool(boolean value) {
        return value ? 1.0 : 0.0;
    }

    static {
        register("upper", 1, 1, (a, e, l) -> text(a, 0, e, l).toUpperCase(Locale.ROOT));
        register("lower", 1, 1, (a, e, l) -> text(a, 0, e, l).toLowerCase(Locale.ROOT));
        register("trim", 1, 1, (a, e, l) -> text(a, 0, e, l).strip());
        register("reverse", 1, 1, (a, e, l) -> new StringBuilder(text(a, 0, e, l)).reverse().toString());
        register("str", 1, 1, (a, e, l) -> text(a, 0, e, l));
        register("quote", 1, 1, (a, e, l) -> {
            String s = text(a, 0, e, l);
            StringBuilder out = new StringBuilder(s.length() + 2).append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '"' || c == '\\') out.append('\\').append(c);
                else if (c == '\n') out.append("\\n");
                else if (c >= ' ') out.append(c);
            }
            return out.append('"').toString();
        });
        register("substring", 2, 3, (a, e, l) -> {
            String s = text(a, 0, e, l);
            int start = clampIndex(num(a, 1, e, l), s.length());
            int end = a.length > 2 ? clampIndex(num(a, 2, e, l), s.length()) : s.length();
            return end <= start ? "" : s.substring(start, end);
        });
        register("break", 2, 3, (a, e, l) -> {
            String s = text(a, 0, e, l);
            String sep = a.length > 2 ? text(a, 2, e, l) : ",";
            double n = num(a, 1, e, l);
            if (s.isEmpty() || sep.isEmpty() || n == 0 || !Double.isFinite(n)) return "";
            String[] parts = s.split(Pattern.quote(sep), -1);
            int i = (int) n;
            int at = i > 0 ? i - 1 : parts.length + i;
            return at < 0 || at >= parts.length ? "" : parts[at].trim();
        });
        register("replace", 3, 3, (a, e, l) -> {
            String s = text(a, 0, e, l);
            try {
                return Strs.cap(Strs.pattern(text(a, 1, e, l)).matcher(s).replaceAll(text(a, 2, e, l)));
            } catch (RuntimeException ex) {
                return s;
            }
        });
        register("replace_text", 3, 3, (a, e, l) -> {
            String s = text(a, 0, e, l);
            String find = text(a, 1, e, l);
            return find.isEmpty() ? s : Strs.cap(s.replace(find, text(a, 2, e, l)));
        });
        register("filter", 2, 2, (a, e, l) -> {
            Matcher m = Strs.pattern(text(a, 1, e, l)).matcher(text(a, 0, e, l));
            StringBuilder out = new StringBuilder();
            while (m.find()) out.append(m.group());
            return out.toString();
        });
        register("find", 2, 3, (a, e, l) -> {
            Matcher m = Strs.pattern(text(a, 1, e, l)).matcher(text(a, 0, e, l));
            if (!m.find()) return "";
            int group = a.length > 2 ? (int) num(a, 2, e, l) : 0;
            if (group < 0 || group > m.groupCount()) return "";
            String found = m.group(group);
            return found == null ? "" : found;
        });
        register("char", 1, Integer.MAX_VALUE, (a, e, l) -> {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < a.length; i++) {
                int code = (int) num(a, i, e, l);
                if (Character.isValidCodePoint(code)) out.appendCodePoint(code);
            }
            return out.toString();
        });
        register("repeat", 2, 2, (a, e, l) -> {
            String s = text(a, 0, e, l);
            int times = (int) Math.max(0, num(a, 1, e, l));
            if (s.isEmpty() || times == 0) return "";
            times = (int) Math.min(times, Strs.MAX_LENGTH / s.length());
            return s.repeat(times);
        });
        register("pad_left", 2, 3, (a, e, l) -> pad(a, e, l, true));
        register("pad_right", 2, 3, (a, e, l) -> pad(a, e, l, false));
        register("format", 2, 2, (a, e, l) -> {
            int decimals = (int) Math.max(0, Math.min(16, num(a, 1, e, l)));
            return String.format(Locale.ROOT, "%." + decimals + "f", num(a, 0, e, l));
        });
        register("translate", 1, Integer.MAX_VALUE, (a, e, l) -> {
            Object[] parts = new Object[a.length - 1];
            for (int i = 1; i < a.length; i++) parts[i - 1] = Strs.component(arg(a, i, e, l));
            return Component.translatable(text(a, 0, e, l), parts);
        });
        registerTwin("if", 3, 3, (a, e, l) -> Strs.truthy(arg(a, 0, e, l)) ? arg(a, 1, e, l) : arg(a, 2, e, l));
        register("gui_text", 2, 2, (a, e, l) -> {
            if (!(e instanceof LivingEntity living)) return "";
            ResourceLocation gui = ResourceLocation.tryParse(text(a, 0, e, l));
            if (gui == null) return "";
            return GuiPower.textValue(living, gui, text(a, 1, e, l)).orElse("");
        });

        register("nbt", 1, 1, (a, e, l) -> {
            if (e == null || e.level().isClientSide) return "";
            return read(entityData(e), text(a, 0, e, l));
        });
        register("storage", 2, 2, (a, e, l) -> {
            Level at = e != null ? e.level() : l;
            MinecraftServer server = at == null ? null : at.getServer();
            ResourceLocation id = ResourceLocation.tryParse(text(a, 0, e, l));
            if (server == null || id == null) return "";
            return read(server.getCommandStorage().get(id), text(a, 1, e, l));
        });

        registerTwin("length", 1, 1, (a, e, l) -> (double) text(a, 0, e, l).length());
        register("number", 1, 1, (a, e, l) -> Strs.number(arg(a, 0, e, l)));
        register("code", 1, 2, (a, e, l) -> {
            String s = text(a, 0, e, l);
            int index = a.length > 1 ? (int) num(a, 1, e, l) : 0;
            if (index < 0) index += s.length();
            return index < 0 || index >= s.length() ? 0.0 : (double) s.codePointAt(index);
        });
        register("index_of", 2, 2, (a, e, l) -> (double) text(a, 0, e, l).indexOf(text(a, 1, e, l)));
        register("count", 2, 2, (a, e, l) -> {
            Matcher m = Strs.pattern(text(a, 1, e, l)).matcher(text(a, 0, e, l));
            int found = 0;
            while (m.find()) found++;
            return (double) found;
        });
        register("matches", 2, 2, (a, e, l) -> bool(Strs.pattern(text(a, 1, e, l)).matcher(text(a, 0, e, l)).matches()));
        register("contains", 2, 2, (a, e, l) -> bool(text(a, 0, e, l).contains(text(a, 1, e, l))));
        register("starts_with", 2, 2, (a, e, l) -> bool(text(a, 0, e, l).startsWith(text(a, 1, e, l))));
        register("ends_with", 2, 2, (a, e, l) -> bool(text(a, 0, e, l).endsWith(text(a, 1, e, l))));
        register("equals", 2, 2, (a, e, l) -> bool(text(a, 0, e, l).equals(text(a, 1, e, l))));
    }

    private static final Map<String, NbtPathArgument.NbtPath> PATHS = new ConcurrentHashMap<>();

    private static final class DataMemo {
        java.lang.ref.WeakReference<Entity> entity = new java.lang.ref.WeakReference<>(null);
        long time = Long.MIN_VALUE;
        CompoundTag tag;
    }

    private static final ThreadLocal<DataMemo> DATA = ThreadLocal.withInitial(DataMemo::new);

    private static CompoundTag entityData(Entity entity) {
        DataMemo memo = DATA.get();
        long now = entity.level().getGameTime();
        if (memo.entity.get() != entity || memo.time != now || memo.tag == null) {
            memo.entity = new java.lang.ref.WeakReference<>(entity);
            memo.time = now;
            memo.tag = entity.saveWithoutId(new CompoundTag());
        }
        return memo.tag;
    }

    private static String read(CompoundTag root, String path) {
        if (path.isEmpty()) return Strs.cap(root.getAsString());
        NbtPathArgument.NbtPath parsed = PATHS.get(path);
        if (parsed == null) {
            try {
                parsed = new NbtPathArgument().parse(new StringReader(path));
            } catch (CommandSyntaxException ex) {
                return "";
            }
            if (PATHS.size() < 256) PATHS.putIfAbsent(path, parsed);
        }
        try {
            List<Tag> found = parsed.get(root);
            if (found.isEmpty()) return "";
            Tag tag = found.get(0);
            return Strs.cap(tag instanceof StringTag string ? string.getAsString() : tag.getAsString());
        } catch (CommandSyntaxException ex) {
            return "";
        }
    }

    private static String pad(StrNode[] a, @Nullable Entity e, @Nullable Level l, boolean left) {
        String s = text(a, 0, e, l);
        int width = (int) Math.min(Strs.MAX_LENGTH, Math.max(0, num(a, 1, e, l)));
        String with = a.length > 2 ? text(a, 2, e, l) : " ";
        if (with.isEmpty() || s.length() >= width) return s;
        StringBuilder fill = new StringBuilder(width - s.length());
        while (fill.length() < width - s.length()) fill.append(with);
        fill.setLength(width - s.length());
        return left ? fill + s : s + fill;
    }
}
