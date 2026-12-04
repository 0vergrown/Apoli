package dev.overgrown.apoli.gamerule;

import com.mojang.datafixers.util.Either;
import com.google.gson.JsonElement;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.expr.ExprParser;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.loader.JsonDataFiles;
import dev.overgrown.apoli.loader.LoadProblems;
import dev.overgrown.apoli.network.payload.GameRulesS2C;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public final class DataGameRules {
    private DataGameRules() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final String DIR = "gamerules";
    private static final String SAVE_NAME = "apoli_gamerules";

    public enum Type implements StringRepresentable {
        BOOLEAN, INTEGER;

        public static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Rule(Type type, int defaultValue, int min, int max) {
        static final Codec<Integer> DEFAULT_VALUE = Codec.either(Codec.INT, Codec.BOOL)
            .xmap(either -> either.map(number -> number, flag -> flag ? 1 : 0), Either::left);

        static final Codec<Rule> CODEC = RecordCodecBuilder.<Rule>create(i -> i.group(
            Type.CODEC.fieldOf("type").forGetter(Rule::type),
            DEFAULT_VALUE.optionalFieldOf("default", 0).forGetter(Rule::defaultValue),
            Codec.INT.optionalFieldOf("min", Integer.MIN_VALUE).forGetter(Rule::min),
            Codec.INT.optionalFieldOf("max", Integer.MAX_VALUE).forGetter(Rule::max)
        ).apply(i, Rule::new)).flatXmap(Rule::checked, DataResult::success);

        private DataResult<Rule> checked() {
            if (type == Type.BOOLEAN) return DataResult.success(new Rule(type, defaultValue != 0 ? 1 : 0, 0, 1));
            if (min > max) return DataResult.error(() -> "min is larger than max");
            return DataResult.success(new Rule(type, Mth.clamp(defaultValue, min, max), min, max));
        }

        int clamp(int value) {
            return type == Type.BOOLEAN ? (value != 0 ? 1 : 0) : Mth.clamp(value, min, max);
        }

        String display(int value) {
            return type == Type.BOOLEAN ? String.valueOf(value != 0) : String.valueOf(value);
        }
    }

    public static final class Handle {
        private final ResourceLocation id;
        private final String key;
        private volatile int server;
        private volatile int client;

        private Handle(ResourceLocation id) {
            this.id = id;
            this.key = id.toString();
        }

        public int value(@Nullable Level level) {
            return level != null && level.isClientSide() ? client : server;
        }
    }

    private static final Map<ResourceLocation, Handle> HANDLES = new ConcurrentHashMap<>();

    public static Handle handle(ResourceLocation id) {
        Handle handle = HANDLES.get(id);
        if (handle != null) return handle;
        Handle created = HANDLES.computeIfAbsent(id, Handle::new);
        refresh(created);
        return created;
    }

    private static void refresh(Handle handle) {
        Rule rule = rules.get(handle.id);
        handle.server = rule == null ? 0 : stored(handle, rule);
    }

    private static void refreshAll() {
        for (Handle handle : HANDLES.values()) refresh(handle);
    }

    private static volatile Map<ResourceLocation, Rule> rules = Map.of();
    private static @Nullable Values saved;
    private static @Nullable MinecraftServer server;

    public static void init() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Loader());
        ServerLifecycleEvents.SERVER_STARTED.register(started -> {
            server = started;
            saved = started.overworld().getDataStorage().computeIfAbsent(Values.FACTORY, SAVE_NAME);
            refreshAll();
            addCommands(started);
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((reloaded, resources, success) -> {
            addCommands(reloaded);
            sendAll(reloaded);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> {
            server = null;
            saved = null;
            refreshAll();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, joined) -> joined.execute(() -> send(handler.getPlayer(), payload())));
        ExprParser.registerIdFunction("gamerule", (rule, args, name, at) -> {
            Handle handle = handle(rule);
            return new ExprVars.ResolvedVar(
                (entity, container, level, value) -> handle.value(level != null ? level : entity != null ? entity.level() : null), false);
        });
        GameRuleCondition.register();
    }

    private static final class Loader extends SimplePreparableReloadListener<Map<ResourceLocation, JsonElement>>
        implements IdentifiableResourceReloadListener {
        private volatile Map<ResourceLocation, JsonDataFiles.Source> sources = Map.of();

        @Override
        public ResourceLocation getFabricId() {
            return Apoli.id("gamerules_reloader");
        }

        @Override
        protected Map<ResourceLocation, JsonElement> prepare(ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, JsonDataFiles.Source> found = new HashMap<>();
            Map<ResourceLocation, JsonElement> loaded = JsonDataFiles.load(manager, DIR, LOG, found);
            sources = found;
            return loaded;
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> data, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Rule> found = new TreeMap<>();
            Map<ResourceLocation, JsonDataFiles.Source> files = sources;
            for (Map.Entry<ResourceLocation, JsonElement> e : data.entrySet()) {
                ResourceLocation id = e.getKey();
                LoadProblems.parse("gamerule", id, files.get(id), "$", Rule.CODEC, new Dynamic<>(JsonOps.INSTANCE, e.getValue()))
                    .ifPresent(rule -> found.put(id, rule));
            }
            rules = Map.copyOf(found);
            refreshAll();
            if (!found.isEmpty()) LOG.info("[Apoli] Loaded {} data pack gamerule(s).", found.size());
        }
    }

    private static void addCommands(MinecraftServer s) {
        Map<ResourceLocation, Rule> current = rules;
        if (current.isEmpty()) return;
        CommandDispatcher<CommandSourceStack> dispatcher = s.getCommands().getDispatcher();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("gamerule").requires(source -> source.hasPermission(2));
        for (Map.Entry<ResourceLocation, Rule> entry : current.entrySet()) {
            ResourceLocation id = entry.getKey();
            Rule rule = entry.getValue();
            ArgumentType<?> argument = rule.type() == Type.BOOLEAN ? BoolArgumentType.bool() : IntegerArgumentType.integer(rule.min(), rule.max());
            root.then(Commands.literal(id.toString())
                .executes(c -> query(c, id))
                .then(Commands.argument("value", argument).executes(c -> set(c, id, rule.type() == Type.BOOLEAN
                    ? (BoolArgumentType.getBool(c, "value") ? 1 : 0) : IntegerArgumentType.getInteger(c, "value")))));
        }
        dispatcher.register(root);
        for (ServerPlayer player : s.getPlayerList().getPlayers()) s.getCommands().sendCommands(player);
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("gamerule").requires(source -> source.hasPermission(2))
            .then(Commands.argument("rule", ResourceLocationArgument.id())
                .executes(c -> queryAny(c, ResourceLocationArgument.getId(c, "rule")))
                .then(Commands.argument("value", StringArgumentType.word())
                    .executes(c -> setText(c, ResourceLocationArgument.getId(c, "rule"), StringArgumentType.getString(c, "value"))))));
    }

    private static int queryAny(CommandContext<CommandSourceStack> c, ResourceLocation id) {
        return rules.containsKey(id) ? query(c, id) : unknown(c, id);
    }

    private static int setText(CommandContext<CommandSourceStack> c, ResourceLocation id, String text) {
        Rule rule = rules.get(id);
        if (rule == null) return unknown(c, id);
        if (rule.type() == Type.BOOLEAN) {
            if (text.equals("true")) return set(c, id, 1);
            if (text.equals("false")) return set(c, id, 0);
            c.getSource().sendFailure(Component.literal("The gamerule " + id + " takes true or false, not " + text + "."));
            return 0;
        }
        int value;
        try {
            value = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            c.getSource().sendFailure(Component.literal("The gamerule " + id + " takes a whole number, not " + text + "."));
            return 0;
        }
        if (value < rule.min() || value > rule.max()) {
            c.getSource().sendFailure(Component.literal("The gamerule " + id + " takes a number from " + rule.min() + " to " + rule.max() + "."));
            return 0;
        }
        return set(c, id, value);
    }

    private static int unknown(CommandContext<CommandSourceStack> c, ResourceLocation id) {
        c.getSource().sendFailure(Component.literal("Unknown gamerule " + id + "."));
        return 0;
    }

    private static int query(CommandContext<CommandSourceStack> c, ResourceLocation id) {
        Rule rule = rules.get(id);
        if (rule == null) {
            c.getSource().sendFailure(Component.literal("The gamerule " + id + " is no longer defined by any data pack."));
            return 0;
        }
        int value = handle(id).server;
        c.getSource().sendSuccess(() -> Component.translatable("commands.gamerule.query", id.toString(), rule.display(value)), false);
        return value;
    }

    private static int set(CommandContext<CommandSourceStack> c, ResourceLocation id, int value) {
        Rule rule = rules.get(id);
        Values values = saved;
        if (rule == null || values == null) {
            c.getSource().sendFailure(Component.literal("The gamerule " + id + " is no longer defined by any data pack."));
            return 0;
        }
        int clamped = rule.clamp(value);
        Handle handle = handle(id);
        values.values.put(handle.key, clamped);
        values.setDirty();
        handle.server = clamped;
        sendAll(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Component.translatable("commands.gamerule.set", id.toString(), rule.display(clamped)), true);
        return clamped;
    }

    private static int stored(Handle handle, Rule rule) {
        Values values = saved;
        Integer stored = values == null ? null : values.values.get(handle.key);
        return stored == null ? rule.defaultValue() : rule.clamp(stored);
    }

    private static volatile Map<String, GameRules.Key<?>> vanillaKeys;

    public static @Nullable GameRules.Key<?> vanillaKey(String name) {
        Map<String, GameRules.Key<?>> keys = vanillaKeys;
        if (keys == null) {
            Map<String, GameRules.Key<?>> found = new HashMap<>();
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) {
                    found.put(key.getId(), key);
                }
            });
            vanillaKeys = keys = Map.copyOf(found);
        }
        return keys.get(name);
    }

    public static int vanillaValue(@Nullable GameRules.Key<?> key, @Nullable Level level) {
        if (key == null || level == null) return 0;
        GameRules.Value<?> value = level.getGameRules().getRule(key);
        if (value instanceof GameRules.BooleanValue b) return b.get() ? 1 : 0;
        if (value instanceof GameRules.IntegerValue n) return n.get();
        return 0;
    }

    static @Nullable Level serverLevel() {
        MinecraftServer s = server;
        return s == null ? null : s.overworld();
    }

    public static void applyClient(Map<ResourceLocation, Integer> values) {
        for (Handle handle : HANDLES.values()) {
            Integer value = values.get(handle.id);
            handle.client = value == null ? 0 : value;
        }
        values.forEach((id, value) -> handle(id).client = value);
    }

    public static void clearClient() {
        for (Handle handle : HANDLES.values()) handle.client = 0;
    }

    private static GameRulesS2C payload() {
        Map<ResourceLocation, Integer> values = new HashMap<>();
        rules.forEach((id, rule) -> values.put(id, handle(id).server));
        return new GameRulesS2C(values);
    }

    private static void sendAll(MinecraftServer s) {
        GameRulesS2C payload = payload();
        for (ServerPlayer player : s.getPlayerList().getPlayers()) send(player, payload);
    }

    private static void send(ServerPlayer player, GameRulesS2C payload) {
        if (player.connection == null) return;
        if (ServerPlayNetworking.canSend(player, GameRulesS2C.TYPE)) ServerPlayNetworking.send(player, payload);
    }

    private static final class Values extends SavedData {
        final Map<String, Integer> values = new HashMap<>();

        static final SavedData.Factory<Values> FACTORY = new SavedData.Factory<>(Values::new, Values::read, null);

        static Values read(CompoundTag tag, HolderLookup.Provider registries) {
            Values out = new Values();
            for (String key : tag.getAllKeys()) out.values.put(key, tag.getInt(key));
            return out;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            values.forEach(tag::putInt);
            return tag;
        }
    }
}
