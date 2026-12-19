package dev.overgrown.apoli.enchantment.loot;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Multimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.enchantment.EnchantmentContexts;
import dev.overgrown.apoli.enchantment.LevelBasedValue;
import dev.overgrown.apoli.loot.LootCodecs;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataResolver;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.providers.number.LootNumberProviderType;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ModernLootConditions {
    private ModernLootConditions() {}

    public static final ResourceLocation MODERN_ID = Apoli.id("modern");
    public static final ResourceLocation ENCHANTMENT_LEVEL_ID = Apoli.id("enchantment_level");

    public static final LootItemConditionType MODERN = new LootItemConditionType(new Serializer<LootItemCondition>() {
        @Override
        public void serialize(JsonObject json, LootItemCondition condition, JsonSerializationContext context) {
            if (condition instanceof Compiled compiled) json.add("term", compiled.source());
        }

        @Override
        public LootItemCondition deserialize(JsonObject json, JsonDeserializationContext context) {
            JsonElement term = json.get("term");
            if (term == null) throw new JsonSyntaxException("Missing term");
            return compile(term).getOrThrow(false, message -> {});
        }
    });

    public static final LootNumberProviderType ENCHANTMENT_LEVEL = new LootNumberProviderType(new Serializer<NumberProvider>() {
        @Override
        public void serialize(JsonObject json, NumberProvider provider, JsonSerializationContext context) {
            if (provider instanceof EnchantmentLevel level) {
                json.add("amount", LevelBasedValue.CODEC.encodeStart(JsonOps.INSTANCE, level.amount()).getOrThrow(false, message -> {}));
            }
        }

        @Override
        public NumberProvider deserialize(JsonObject json, JsonDeserializationContext context) {
            JsonElement amount = json.get("amount");
            if (amount == null) throw new JsonSyntaxException("Missing amount");
            return new EnchantmentLevel(LevelBasedValue.CODEC.parse(JsonOps.INSTANCE, amount)
                .getOrThrow(false, message -> {}));
        }
    });

    private static final LootDataResolver NO_DATA = new LootDataResolver() {
        @Override
        public <T> T getElement(LootDataId<T> id) {
            return null;
        }
    };

    public static void register() {
        if (!BuiltInRegistries.LOOT_CONDITION_TYPE.containsKey(MODERN_ID)) {
            Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, MODERN_ID, MODERN);
        }
        if (!BuiltInRegistries.LOOT_NUMBER_PROVIDER_TYPE.containsKey(ENCHANTMENT_LEVEL_ID)) {
            Registry.register(BuiltInRegistries.LOOT_NUMBER_PROVIDER_TYPE, ENCHANTMENT_LEVEL_ID, ENCHANTMENT_LEVEL);
        }
    }

    public static Codec<LootItemCondition> codec(LootContextParamSet params) {
        return ExtraCodecs.JSON.flatXmap(
            json -> compile(json).flatMap(condition -> validate(condition, params)),
            condition -> condition instanceof Compiled compiled
                ? DataResult.success(compiled.source())
                : DataResult.error(() -> "Not an enchantment effect condition: " + condition));
    }

    public static DataResult<LootItemCondition> validate(LootItemCondition condition, LootContextParamSet params) {
        ValidationContext context = new ValidationContext(params, NO_DATA);
        condition.validate(context);
        Multimap<String, String> problems = context.getProblems();
        if (problems.isEmpty()) return DataResult.success(condition);
        return DataResult.error(() -> "Validation error in enchantment effect condition: " + problems);
    }

    public static DataResult<LootItemCondition> compile(JsonElement json) {
        if (!json.isJsonObject()) return DataResult.error(() -> "Expected a loot condition object, got " + json);
        JsonObject object = json.getAsJsonObject();
        JsonElement typeElement = object.get("condition");
        if (typeElement == null || !typeElement.isJsonPrimitive()) return DataResult.error(() -> "Missing loot condition type");
        ResourceLocation type = ResourceLocation.tryParse(typeElement.getAsString());
        if (type == null) return DataResult.error(() -> "Not a valid loot condition type: " + typeElement);
        if (type.getNamespace().equals("minecraft")) {
            switch (type.getPath()) {
                case "all_of":
                    return terms(object).map(list -> new AllOf(json, list));
                case "any_of":
                    return terms(object).map(list -> new AnyOf(json, list));
                case "inverted": {
                    JsonElement term = object.get("term");
                    if (term == null) return DataResult.error(() -> "Missing term");
                    return compile(term).map(compiled -> new Inverted(json, compiled));
                }
                case "entity_properties":
                    return EntityProperties.CODEC.parse(JsonOps.INSTANCE, object).map(parts -> new EntityProperties(json, parts.target(), parts.predicate()));
                case "damage_source_properties":
                    return DamageSourceParts.CODEC.parse(JsonOps.INSTANCE, object).map(parts -> new DamageSourceProperties(json, parts.predicate()));
                case "location_check":
                    return LocationParts.CODEC.parse(JsonOps.INSTANCE, object).map(parts -> new LocationCheck(json, parts.predicate(), parts.x(), parts.y(), parts.z()));
                case "match_tool":
                    return ToolParts.CODEC.parse(JsonOps.INSTANCE, object).map(parts -> new MatchTool(json, parts.predicate()));
                case "enchantment_active_check":
                    return ActiveParts.CODEC.parse(JsonOps.INSTANCE, object).map(parts -> new EnchantmentActiveCheck(json, parts.active()));
                case "random_chance": {
                    JsonElement chance = object.get("chance");
                    if (chance == null) return DataResult.error(() -> "Missing chance");
                    return LootCodecs.NUMBER.parse(JsonOps.INSTANCE, legacy(chance)).map(provider -> new RandomChance(json, provider));
                }
                case "random_chance_with_enchanted_bonus":
                    return BonusParts.CODEC.parse(JsonOps.INSTANCE, object)
                        .map(parts -> new RandomChanceWithEnchantedBonus(json, parts.unenchantedChance(), parts.enchantedChance(), parts.enchantment()));
                default:
                    break;
            }
        }
        return LootCodecs.CONDITION.parse(JsonOps.INSTANCE, legacy(object)).map(vanilla -> new Vanilla(json, vanilla));
    }

    private static DataResult<List<LootItemCondition>> terms(JsonObject object) {
        JsonElement element = object.get("terms");
        if (element == null || !element.isJsonArray()) return DataResult.error(() -> "Missing terms");
        List<LootItemCondition> out = new ArrayList<>();
        for (JsonElement term : element.getAsJsonArray()) {
            DataResult<LootItemCondition> compiled = compile(term);
            if (compiled.error().isPresent()) return DataResult.error(compiled.error().get()::message);
            out.add(compiled.result().orElseThrow());
        }
        return DataResult.success(List.copyOf(out));
    }

    static JsonElement legacy(JsonElement element) {
        if (element.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) out.add(legacy(child));
            return out;
        }
        if (!element.isJsonObject()) return element;
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                String text = value.getAsString();
                if ((key.equals("entity") || key.equals("target"))) {
                    out.add(key, new JsonPrimitive(ModernCodecs.legacyTarget(text)));
                    continue;
                }
                if (key.equals("type") && (text.equals("minecraft:enchantment_level") || text.equals("enchantment_level"))) {
                    out.add(key, new JsonPrimitive(ENCHANTMENT_LEVEL_ID.toString()));
                    continue;
                }
            }
            out.add(key, legacy(value));
        }
        return out;
    }

    public interface Compiled extends LootItemCondition {
        JsonElement source();

        @Override
        default LootItemConditionType getType() {
            return MODERN;
        }
    }

    public record Vanilla(JsonElement source, LootItemCondition vanilla) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            return vanilla.test(context);
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return vanilla.getReferencedContextParams();
        }

        @Override
        public void validate(ValidationContext context) {
            vanilla.validate(context);
        }
    }

    public record AllOf(JsonElement source, List<LootItemCondition> terms) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            for (int i = 0; i < terms.size(); i++) {
                if (!terms.get(i).test(context)) return false;
            }
            return true;
        }

        @Override
        public void validate(ValidationContext context) {
            for (int i = 0; i < terms.size(); i++) terms.get(i).validate(context.forChild(".term[" + i + "]"));
        }
    }

    public record AnyOf(JsonElement source, List<LootItemCondition> terms) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            for (int i = 0; i < terms.size(); i++) {
                if (terms.get(i).test(context)) return true;
            }
            return false;
        }

        @Override
        public void validate(ValidationContext context) {
            for (int i = 0; i < terms.size(); i++) terms.get(i).validate(context.forChild(".term[" + i + "]"));
        }
    }

    public record Inverted(JsonElement source, LootItemCondition term) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            return !term.test(context);
        }

        @Override
        public void validate(ValidationContext context) {
            term.validate(context);
        }
    }

    public record EntityProperties(JsonElement source, LootContext.EntityTarget target, Optional<ModernEntityPredicate> predicate) implements Compiled {
        private record Parts(LootContext.EntityTarget target, Optional<ModernEntityPredicate> predicate) {}

        static final Codec<Parts> CODEC = RecordCodecBuilder.create(i -> i.group(
            ModernCodecs.TARGET.fieldOf("entity").forGetter(Parts::target),
            LoggedOptionalField.strict("predicate", ModernEntityPredicate.LAZY).forGetter(Parts::predicate)
        ).apply(i, Parts::new));

        @Override
        public boolean test(LootContext context) {
            Entity entity = context.getParamOrNull(target.getParam());
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            return predicate.isEmpty() || predicate.get().matches(context.getLevel(), origin, entity);
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(LootContextParams.ORIGIN, target.getParam());
        }
    }

    private record DamageSourceParts(Optional<ModernDamageSourcePredicate> predicate) {
        static final Codec<DamageSourceParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("predicate", ModernDamageSourcePredicate.CODEC).forGetter(DamageSourceParts::predicate)
        ).apply(i, DamageSourceParts::new));
    }

    public record DamageSourceProperties(JsonElement source, Optional<ModernDamageSourcePredicate> predicate) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            DamageSource damage = context.getParamOrNull(LootContextParams.DAMAGE_SOURCE);
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (origin == null || damage == null) return false;
            return predicate.isEmpty() || predicate.get().matches(context.getLevel(), origin, damage);
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(LootContextParams.ORIGIN, LootContextParams.DAMAGE_SOURCE);
        }
    }

    private record LocationParts(Optional<ModernLocationPredicate> predicate, int x, int y, int z) {
        static final Codec<LocationParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("predicate", ModernLocationPredicate.CODEC).forGetter(LocationParts::predicate),
            LoggedOptionalField.strict("offsetX", Codec.INT, 0).forGetter(LocationParts::x),
            LoggedOptionalField.strict("offsetY", Codec.INT, 0).forGetter(LocationParts::y),
            LoggedOptionalField.strict("offsetZ", Codec.INT, 0).forGetter(LocationParts::z)
        ).apply(i, LocationParts::new));
    }

    public record LocationCheck(JsonElement source, Optional<ModernLocationPredicate> predicate, int x, int y, int z) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            return origin != null && (predicate.isEmpty() || predicate.get().matches(context.getLevel(), origin.x + x, origin.y + y, origin.z + z));
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(LootContextParams.ORIGIN);
        }
    }

    private record ToolParts(Optional<ModernItemPredicate> predicate) {
        static final Codec<ToolParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("predicate", ModernItemPredicate.CODEC).forGetter(ToolParts::predicate)
        ).apply(i, ToolParts::new));
    }

    public record MatchTool(JsonElement source, Optional<ModernItemPredicate> predicate) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
            return tool != null && (predicate.isEmpty() || predicate.get().test(tool));
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(LootContextParams.TOOL);
        }
    }

    private record ActiveParts(boolean active) {
        static final Codec<ActiveParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("active").forGetter(ActiveParts::active)
        ).apply(i, ActiveParts::new));
    }

    public record EnchantmentActiveCheck(JsonElement source, boolean active) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            return context.getParam(EnchantmentContexts.ENCHANTMENT_ACTIVE) == active;
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(EnchantmentContexts.ENCHANTMENT_ACTIVE);
        }
    }

    public record RandomChance(JsonElement source, NumberProvider chance) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            float threshold = chance.getFloat(context);
            return context.getRandom().nextFloat() < threshold;
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return chance.getReferencedContextParams();
        }

        @Override
        public void validate(ValidationContext context) {
            Compiled.super.validate(context);
            chance.validate(context.forChild(".chance"));
        }
    }

    private record BonusParts(float unenchantedChance, LevelBasedValue enchantedChance, ResourceKey<Enchantment> enchantment) {
        static final Codec<BonusParts> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(0.0F, 1.0F).fieldOf("unenchanted_chance").forGetter(BonusParts::unenchantedChance),
            LevelBasedValue.CODEC.fieldOf("enchanted_chance").forGetter(BonusParts::enchantedChance),
            ResourceKey.codec(Registries.ENCHANTMENT).fieldOf("enchantment").forGetter(BonusParts::enchantment)
        ).apply(i, BonusParts::new));
    }

    public record RandomChanceWithEnchantedBonus(JsonElement source, float unenchantedChance, LevelBasedValue enchantedChance,
                                                 ResourceKey<Enchantment> enchantment) implements Compiled {
        @Override
        public boolean test(LootContext context) {
            Entity entity = context.getParamOrNull(LootContextParams.KILLER_ENTITY);
            Enchantment found = BuiltInRegistries.ENCHANTMENT.get(enchantment);
            int level = found != null && entity instanceof LivingEntity living ? EnchantmentHelper.getEnchantmentLevel(found, living) : 0;
            float chance = level > 0 ? enchantedChance.calculate(level) : unenchantedChance;
            return context.getRandom().nextFloat() < chance;
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(LootContextParams.KILLER_ENTITY);
        }
    }

    public record EnchantmentLevel(LevelBasedValue amount) implements NumberProvider {
        @Override
        public float getFloat(LootContext context) {
            return amount.calculate(context.getParam(EnchantmentContexts.ENCHANTMENT_LEVEL));
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return ImmutableSet.of(EnchantmentContexts.ENCHANTMENT_LEVEL);
        }

        @Override
        public LootNumberProviderType getType() {
            return ENCHANTMENT_LEVEL;
        }
    }
}
