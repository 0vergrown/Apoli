package dev.overgrown.apoli.data.message;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class MessageFilter {

    public enum MatchMode implements StringRepresentable {
        CONTAINS("contains"),
        FULL("full"),
        WORD("word"),
        STARTS_WITH("starts_with"),
        ENDS_WITH("ends_with");

        public static final Codec<MatchMode> CODEC = StringRepresentable.fromEnum(MatchMode::values);
        private final String name;

        MatchMode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final String TARGET_GROUP = "target";

    private final Optional<String> filter;
    private final List<CommandSyntax> commands;
    private final MatchMode matchMode;
    private final boolean literal;
    private final boolean caseInsensitive;
    private final boolean inverted;
    private final Optional<String> replacement;
    private final Optional<EntityAction> beforeAction;
    private final Optional<EntityAction> afterAction;
    private final boolean prevent;
    private final Optional<BiEntityAction> biEntityAction;
    private final Optional<BiEntityCondition> biEntityCondition;

    private final boolean targetGroup;
    private volatile Pattern compiled;

    public MessageFilter(Optional<String> filter, List<CommandSyntax> commands, MatchMode matchMode, boolean literal,
                         boolean caseInsensitive, boolean inverted, Optional<String> replacement,
                         Optional<EntityAction> beforeAction, Optional<EntityAction> afterAction, boolean prevent,
                         Optional<BiEntityAction> biEntityAction, Optional<BiEntityCondition> biEntityCondition) {
        this.filter = filter;
        this.commands = commands;
        this.matchMode = matchMode;
        this.literal = literal;
        this.caseInsensitive = caseInsensitive;
        this.inverted = inverted;
        this.replacement = replacement;
        this.beforeAction = beforeAction;
        this.afterAction = afterAction;
        this.prevent = prevent;
        this.biEntityAction = biEntityAction;
        this.biEntityCondition = biEntityCondition;
        this.targetGroup = !literal && filter.isPresent() && filter.get().contains("(?<" + TARGET_GROUP + ">");

        if (filter.isEmpty()) return;
        if (!literal && TranslationKeyResolver.hasPlaceholder(filter.get())) {
            TranslationKeyResolver.require(filter.get());
        } else {
            this.compiled = compile(filter.get(), matchMode, literal, caseInsensitive, false);
        }
    }

    private Pattern pattern() {
        Pattern current = compiled;
        if (current != null) return current;
        synchronized (this) {
            if (compiled == null) {
                compiled = compile(filter(), matchMode, literal, caseInsensitive, true);
            }
            return compiled;
        }
    }

    private static Pattern compile(String filter, MatchMode matchMode, boolean literal,
                                   boolean caseInsensitive, boolean expandPlaceholders) {
        int flags = caseInsensitive ? Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE : 0;
        if (literal) {
            return Pattern.compile(decorate(Pattern.quote(filter), matchMode), flags);
        }
        String expanded = expandPlaceholders ? TranslationKeyResolver.expandPattern(filter) : filter;
        try {
            return Pattern.compile(decorate(expanded, matchMode), flags);
        } catch (PatternSyntaxException e) {
            Apoli.LOGGER.warn("[Apoli] Message filter \"{}\" is not valid regex ({}); matching it as literal text. "
                + "Set \"literal\": true to silence this.", filter, e.getDescription());
            return Pattern.compile(decorate(Pattern.quote(expanded), matchMode), flags);
        }
    }

    private static String decorate(String pattern, MatchMode matchMode) {
        return switch (matchMode) {
            case CONTAINS -> pattern;
            case FULL -> "^(?:" + pattern + ")$";
            case WORD -> "\\b(?:" + pattern + ")\\b";
            case STARTS_WITH -> "^(?:" + pattern + ")";
            case ENDS_WITH -> "(?:" + pattern + ")$";
        };
    }

    private static final MapCodec<List<CommandSyntax>> COMMAND_FIELD =
        LoggedOptionalField.strict("command", SingleOrList.of(CommandSyntax.CODEC)).xmap(
            found -> found.orElse(List.of()), commands -> commands.isEmpty() ? Optional.empty() : Optional.of(commands));

    public static final MapCodec<MessageFilter> MAP_CODEC = RecordCodecBuilder.<MessageFilter>mapCodec(i -> i.group(
        Codec.STRING.optionalFieldOf("filter").forGetter(f -> f.filter),
        COMMAND_FIELD.forGetter(f -> f.commands),
        MatchMode.CODEC.optionalFieldOf("match_mode", MatchMode.CONTAINS).forGetter(f -> f.matchMode),
        Codec.BOOL.optionalFieldOf("literal", false).forGetter(f -> f.literal),
        Codec.BOOL.optionalFieldOf("case_insensitive", false).forGetter(f -> f.caseInsensitive),
        Codec.BOOL.optionalFieldOf("inverted", false).forGetter(f -> f.inverted),
        Codec.STRING.optionalFieldOf("replacement").forGetter(f -> f.replacement),
        LoggedOptionalField.of("before_action", EntityAction.CODEC).forGetter(f -> f.beforeAction),
        LoggedOptionalField.of("after_action", EntityAction.CODEC).forGetter(f -> f.afterAction),
        Codec.BOOL.optionalFieldOf("prevent", false).forGetter(f -> f.prevent),
        LoggedOptionalField.of("bientity_action", BiEntityAction.CODEC).forGetter(f -> f.biEntityAction),
        LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(f -> f.biEntityCondition)
    ).apply(i, MessageFilter::new)).flatXmap(MessageFilter::checked, DataResult::success);

    private static final Codec<MessageFilter> RECORD_CODEC = MAP_CODEC.codec();

    private static final Codec<MessageFilter> STRING_CODEC = Codec.STRING.xmap(
        MessageFilter::of, MessageFilter::filter);

    public static final Codec<MessageFilter> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<MessageFilter, T>> decode(DynamicOps<T> ops, T input) {
            return (ops.getStringValue(input).result().isPresent() ? STRING_CODEC : RECORD_CODEC).decode(ops, input);
        }

        @Override
        public <T> DataResult<T> encode(MessageFilter filter, DynamicOps<T> ops, T prefix) {
            return RECORD_CODEC.encode(filter, ops, prefix);
        }
    };

    public static MessageFilter of(String filter) {
        return new MessageFilter(Optional.of(filter), List.of(), MatchMode.CONTAINS, false, false, false,
            Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty(), Optional.empty());
    }

    private DataResult<MessageFilter> checked() {
        if (filter.isPresent() != commands.isEmpty()) {
            return DataResult.error(() -> filter.isPresent()
                ? "a message filter takes 'filter' or 'command', not both"
                : "a message filter needs 'filter' to match messages or 'command' to add a command");
        }
        if (isCommand() && (biEntityAction.isPresent() || biEntityCondition.isPresent())
            && commands.stream().noneMatch(CommandSyntax::namesEntities)) {
            return DataResult.error(() -> "'bientity_action' and 'bientity_condition' need a command that names someone, "
                + "such as \"" + commands.get(0).path() + " <player>\"");
        }
        return DataResult.success(this);
    }

    public List<CommandSyntax> commands() {
        return commands;
    }

    public boolean isCommand() {
        return !commands.isEmpty();
    }

    public boolean leadsThrough(String path) {
        for (CommandSyntax command : commands) {
            if (command.paths().contains(path)) return true;
        }
        return false;
    }

    public boolean endsAt(String path) {
        for (CommandSyntax command : commands) {
            if (command.path().equals(path)) return true;
        }
        return false;
    }

    public boolean concerns(Entity sender, Entity target) {
        return biEntityCondition.isEmpty()
            || biEntityCondition.get().test(new BiEntityCtx(sender, target, sender.level()));
    }

    public List<Entity> concerned(Entity sender, Collection<? extends Entity> named) {
        List<Entity> targets = new ArrayList<>(named.size());
        for (Entity target : named) {
            if (concerns(sender, target)) targets.add(target);
        }
        return targets;
    }

    public List<Entity> mentioned(Entity sender, String message) {
        MinecraftServer server = sender.getServer();
        if (server == null || biEntityAction.isEmpty() && biEntityCondition.isEmpty()) return List.of();
        String searched = message;
        if (targetGroup) {
            Matcher matcher = pattern().matcher(message);
            searched = matcher.find() ? matcher.group(TARGET_GROUP) : null;
            if (searched == null) return List.of();
        }
        List<Entity> named = new ArrayList<>(2);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (names(searched, player.getGameProfile().getName())) named.add(player);
        }
        return concerned(sender, named);
    }

    private static boolean names(String text, String player) {
        int last = text.length() - player.length();
        for (int at = 0; at <= last; at++) {
            if (text.regionMatches(true, at, player, 0, player.length())
                && !partOfName(text, at - 1) && !partOfName(text, at + player.length())) return true;
        }
        return false;
    }

    private static boolean partOfName(String text, int at) {
        return at >= 0 && at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || text.charAt(at) == '_');
    }

    public boolean matches(String message) {
        if (filter.isEmpty()) return false;
        Matcher matcher = pattern().matcher(message);
        return matchMode == MatchMode.FULL ? matcher.matches() : matcher.find();
    }

    public boolean inverted() {
        return inverted;
    }

    public String applyReplacement(String message) {
        if (replacement.isEmpty()) return message;
        try {
            return pattern().matcher(message).replaceAll(replacement.get());
        } catch (RuntimeException e) {
            Apoli.LOGGER.warn("[Apoli] Message filter replacement \"{}\" for pattern \"{}\" failed: {}",
                replacement.get(), filter(), e.getMessage());
            return message;
        }
    }

    public boolean hasReplacement() {
        return replacement.isPresent() && filter.isPresent();
    }

    public String filter() {
        return filter.orElse("");
    }

    public MatchMode matchMode() {
        return matchMode;
    }

    public Optional<EntityAction> beforeAction() {
        return beforeAction;
    }

    public Optional<EntityAction> afterAction() {
        return afterAction;
    }

    public boolean prevent() {
        return prevent;
    }

    public Optional<BiEntityAction> biEntityAction() {
        return biEntityAction;
    }

    public Optional<BiEntityCondition> biEntityCondition() {
        return biEntityCondition;
    }
}
