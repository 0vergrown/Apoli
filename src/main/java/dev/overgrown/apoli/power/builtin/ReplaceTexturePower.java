package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.Apoli;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.data.TextureKey;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * apoli:replace_texture. Draws textures differently: "textures" always, each of "rules" only for the items, blocks or
 * entities that pass its condition. With "seen_by": "holder" only the power holder sees it; with "everyone" everyone
 * sees it on the holder's own body and the items they hold or wear. With "overlay" the new block and item textures are
 * drawn on top of the old ones instead of in their place.
 */
public final class ReplaceTexturePower extends PowerType<ReplaceTexturePower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("replace_texture");

    public enum SeenBy implements StringRepresentable {
        HOLDER("holder"),
        EVERYONE("everyone");

        public static final Codec<SeenBy> CODEC = StringRepresentable.fromEnum(SeenBy::values);
        private final String name;

        SeenBy(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * One texture, or the model's own texture names ("layer0", "side", ...) each with its own. A single texture can use
     * a pattern key's groups ("minecraft:block/$1_log"); "$" can't be in an id, so that one is kept as a template.
     */
    public record Target(Optional<ResourceLocation> single, Optional<String> template, Map<String, ResourceLocation> byName) {
        static final Pattern GROUP = Pattern.compile("\\$\\d+");

        private static final Codec<Target> ONE = Codec.STRING.comapFlatMap(s -> {
            String raw = s.trim();
            if (raw.indexOf('$') < 0) return TextureKey.parseId(raw).map(id -> new Target(Optional.of(id), Optional.empty(), Map.of()));
            return TextureKey.parseId(GROUP.matcher(raw).replaceAll("0"))
                .mapError(e -> "Not a texture id: " + raw + " (groups are written $1, $2, ...)")
                .map(ignored -> new Target(Optional.empty(), Optional.of(raw), Map.of()));
        }, t -> t.template.orElseGet(() -> t.single.map(ResourceLocation::toString).orElse("")));

        static final Codec<Target> CODEC = Codec.either(ONE, Codec.unboundedMap(Codec.STRING, TextureKey.ID_CODEC))
            .xmap(e -> e.map(t -> t, m -> new Target(Optional.empty(), Optional.empty(), new LinkedHashMap<>(m))),
                t -> t.byName.isEmpty() ? Either.left(t) : Either.right(t.byName));

        /** Whether this is one texture for everything the key matches, rather than one per texture name. */
        public boolean isSingle() {
            return single.isPresent() || template.isPresent();
        }
    }

    public record Swap(TextureKey key, Target target) {}

    public record Rule(List<Swap> swaps, Optional<ItemCondition> itemCondition, Optional<BlockCondition> blockCondition,
                       Optional<BiEntityCondition> bientityCondition) {
        public boolean unconditional() {
            return itemCondition.isEmpty() && blockCondition.isEmpty() && bientityCondition.isEmpty();
        }
    }

    public record Config(List<Rule> rules, SeenBy seenBy, int priority, boolean overlay) {}

    private static final Codec<List<Swap>> SWAPS = Codec.unboundedMap(Codec.STRING, Target.CODEC).comapFlatMap(map -> {
        List<Swap> swaps = new ArrayList<>(map.size());
        for (Map.Entry<String, Target> e : map.entrySet()) {
            DataResult<TextureKey> key = TextureKey.parse(e.getKey());
            if (key.error().isPresent()) return DataResult.error(() -> key.error().get().message());
            TextureKey k = key.result().get();
            Target t = e.getValue();
            if (t.template().isPresent()) {
                if (k.kind() != TextureKey.Kind.PATTERN) {
                    return DataResult.error(() -> "\"" + e.getKey() + "\" isn't a pattern, so its replacement can't use $1, $2, ...");
                }
                int used = highestGroup(t.template().get());
                if (used > k.groups()) {
                    return DataResult.error(() -> "\"" + e.getKey() + "\" has " + k.groups() + " group(s), so its replacement can't use $" + used);
                }
            }
            if (!t.isSingle() && k.byTexture()) {
                return DataResult.error(() -> "\"" + e.getKey() + "\" is a texture or pattern, so it takes one texture, not one per texture name");
            }
            if (!t.isSingle() && t.byName().isEmpty()) {
                return DataResult.error(() -> "\"" + e.getKey() + "\" has no textures to use");
            }
            swaps.add(new Swap(key.result().get(), e.getValue()));
        }
        return DataResult.success(List.copyOf(swaps));
    }, swaps -> {
        Map<String, Target> map = new LinkedHashMap<>();
        for (Swap s : swaps) map.put(s.key.raw(), s.target);
        return map;
    });

    private static int highestGroup(String template) {
        int highest = 0;
        Matcher m = Target.GROUP.matcher(template);
        while (m.find()) highest = Math.max(highest, Integer.parseInt(m.group().substring(1)));
        return highest;
    }

    private static final Codec<Rule> RULE = RecordCodecBuilder.<Rule>create(i -> i.group(
        SWAPS.fieldOf("textures").forGetter(Rule::swaps),
        LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Rule::itemCondition),
        LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Rule::blockCondition),
        LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Rule::bientityCondition)
    ).apply(i, Rule::new)).flatXmap(rule -> rule.blockCondition().isPresent()
            && (rule.itemCondition().isPresent() || rule.bientityCondition().isPresent())
        ? DataResult.error(() -> "A rule with \"block_condition\" only changes placed blocks, so it can't also have \"item_condition\" or \"bientity_condition\"")
        : DataResult.success(rule), DataResult::success);

    private record Raw(List<Swap> textures, List<Rule> rules, SeenBy seenBy, int priority, boolean overlay) {}

    private static final MapCodec<Config> CODEC = RecordCodecBuilder.<Raw>mapCodec(i -> i.group(
        SWAPS.optionalFieldOf("textures", List.of()).forGetter(Raw::textures),
        RULE.listOf().optionalFieldOf("rules", List.of()).forGetter(Raw::rules),
        SeenBy.CODEC.optionalFieldOf("seen_by", SeenBy.HOLDER).forGetter(Raw::seenBy),
        Codec.INT.optionalFieldOf("priority", 0).forGetter(Raw::priority),
        Codec.BOOL.optionalFieldOf("overlay", false).forGetter(Raw::overlay)
    ).apply(i, Raw::new)).flatXmap(ReplaceTexturePower::toConfig, cfg -> DataResult.success(toRaw(cfg)));

    private static DataResult<Config> toConfig(Raw raw) {
        if (raw.textures.isEmpty() && raw.rules.isEmpty()) {
            return DataResult.error(() -> "apoli:replace_texture needs \"textures\", \"rules\" or both");
        }
        List<Rule> rules = new ArrayList<>(raw.rules.size() + 1);
        if (!raw.textures.isEmpty()) rules.add(new Rule(raw.textures, Optional.empty(), Optional.empty(), Optional.empty()));
        rules.addAll(raw.rules);
        return DataResult.success(new Config(List.copyOf(rules), raw.seenBy, raw.priority, raw.overlay));
    }

    private static Raw toRaw(Config cfg) {
        return new Raw(List.of(), cfg.rules, cfg.seenBy, cfg.priority, cfg.overlay);
    }

    @Override
    public MapCodec<Config> configCodec() {
        return CODEC;
    }
}
