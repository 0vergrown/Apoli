package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.datafixers.util.Pair;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.enchantment.effects.EnchantmentAttributeEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentEntityEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentLocationBasedEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentValueEffect;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Unit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public final class EnchantmentEffectComponents {
    private EnchantmentEffectComponents() {}

    private static final Map<ResourceLocation, EffectComponent<?>> BY_ID = new LinkedHashMap<>();
    private static final List<EffectComponent<?>> ALL = new ArrayList<>();

    public static final Codec<Unit> UNIT = Codec.unit(Unit.INSTANCE);

    public record ChargingSounds(Optional<Holder<SoundEvent>> start, Optional<Holder<SoundEvent>> mid, Optional<Holder<SoundEvent>> end) {
        public static final Codec<ChargingSounds> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("start", SoundEvent.CODEC).forGetter(ChargingSounds::start),
            LoggedOptionalField.strict("mid", SoundEvent.CODEC).forGetter(ChargingSounds::mid),
            LoggedOptionalField.strict("end", SoundEvent.CODEC).forGetter(ChargingSounds::end)
        ).apply(i, ChargingSounds::new));
    }

    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> DAMAGE_PROTECTION =
        register("damage_protection", values(EnchantmentContexts.ENCHANTED_DAMAGE), false);
    public static final EffectComponent<List<ConditionalEffect<Unit>>> DAMAGE_IMMUNITY =
        register("damage_immunity", ConditionalEffect.codec(UNIT, EnchantmentContexts.ENCHANTED_DAMAGE).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> DAMAGE =
        register("damage", values(EnchantmentContexts.ENCHANTED_DAMAGE), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> SMASH_DAMAGE_PER_FALLEN_BLOCK =
        register("smash_damage_per_fallen_block", values(EnchantmentContexts.ENCHANTED_DAMAGE), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> KNOCKBACK =
        register("knockback", values(EnchantmentContexts.ENCHANTED_DAMAGE), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> ARMOR_EFFECTIVENESS =
        register("armor_effectiveness", values(EnchantmentContexts.ENCHANTED_DAMAGE), false);
    public static final EffectComponent<List<TargetedConditionalEffect<EnchantmentEntityEffect>>> POST_ATTACK =
        register("post_attack", TargetedConditionalEffect.codec(EnchantmentEntityEffect.CODEC, EnchantmentContexts.ENCHANTED_DAMAGE).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentEntityEffect>>> HIT_BLOCK =
        register("hit_block", ConditionalEffect.codec(EnchantmentEntityEffect.CODEC, EnchantmentContexts.HIT_BLOCK).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> ITEM_DAMAGE =
        register("item_damage", values(EnchantmentContexts.ENCHANTED_ITEM), false);
    public static final EffectComponent<List<EnchantmentAttributeEffect>> ATTRIBUTES =
        register("attributes", EnchantmentAttributeEffect.CODEC.codec().listOf(), true);
    public static final EffectComponent<List<TargetedConditionalEffect<EnchantmentValueEffect>>> EQUIPMENT_DROPS =
        register("equipment_drops", TargetedConditionalEffect.equipmentDropsCodec(EnchantmentValueEffect.CODEC, EnchantmentContexts.ENCHANTED_DAMAGE).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentLocationBasedEffect>>> LOCATION_CHANGED =
        register("location_changed", ConditionalEffect.codec(EnchantmentLocationBasedEffect.CODEC, EnchantmentContexts.ENCHANTED_LOCATION).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentEntityEffect>>> TICK =
        register("tick", ConditionalEffect.codec(EnchantmentEntityEffect.CODEC, EnchantmentContexts.ENCHANTED_ENTITY).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> AMMO_USE =
        register("ammo_use", values(EnchantmentContexts.ENCHANTED_ITEM), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> PROJECTILE_PIERCING =
        register("projectile_piercing", values(EnchantmentContexts.ENCHANTED_ITEM), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentEntityEffect>>> PROJECTILE_SPAWNED =
        register("projectile_spawned", ConditionalEffect.codec(EnchantmentEntityEffect.CODEC, EnchantmentContexts.ENCHANTED_ENTITY).listOf(), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> PROJECTILE_SPREAD =
        register("projectile_spread", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> PROJECTILE_COUNT =
        register("projectile_count", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> TRIDENT_RETURN_ACCELERATION =
        register("trident_return_acceleration", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> FISHING_TIME_REDUCTION =
        register("fishing_time_reduction", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> FISHING_LUCK_BONUS =
        register("fishing_luck_bonus", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> BLOCK_EXPERIENCE =
        register("block_experience", values(EnchantmentContexts.ENCHANTED_ITEM), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> MOB_EXPERIENCE =
        register("mob_experience", values(EnchantmentContexts.ENCHANTED_ENTITY), false);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> REPAIR_WITH_XP =
        register("repair_with_xp", values(EnchantmentContexts.ENCHANTED_ITEM), false);
    public static final EffectComponent<EnchantmentValueEffect> CROSSBOW_CHARGE_TIME =
        register("crossbow_charge_time", EnchantmentValueEffect.CODEC, true);
    public static final EffectComponent<List<ChargingSounds>> CROSSBOW_CHARGING_SOUNDS =
        register("crossbow_charging_sounds", ChargingSounds.CODEC.listOf(), true);
    public static final EffectComponent<List<Holder<SoundEvent>>> TRIDENT_SOUND =
        register("trident_sound", SoundEvent.CODEC.listOf(), true);
    public static final EffectComponent<Unit> PREVENT_EQUIPMENT_DROP =
        register("prevent_equipment_drop", UNIT, true);
    public static final EffectComponent<Unit> PREVENT_ARMOR_CHANGE =
        register("prevent_armor_change", UNIT, true);
    public static final EffectComponent<EnchantmentValueEffect> TRIDENT_SPIN_ATTACK_STRENGTH =
        register("trident_spin_attack_strength", EnchantmentValueEffect.CODEC, true);
    public static final EffectComponent<List<ConditionalEffect<EnchantmentEntityEffect>>> POST_PIERCING_ATTACK =
        register("post_piercing_attack", ConditionalEffect.codec(EnchantmentEntityEffect.CODEC, EnchantmentContexts.ENCHANTED_DAMAGE).listOf(), false);
    public static final EffectComponent<EnchantmentPowers> POWERS =
        register(Apoli.id("powers"), EnchantmentPowers.CODEC, false);

    public static final Codec<Effects> CODEC = new EffectsCodec();

    private static Codec<List<ConditionalEffect<EnchantmentValueEffect>>> values(net.minecraft.world.level.storage.loot.parameters.LootContextParamSet params) {
        return ConditionalEffect.codec(EnchantmentValueEffect.CODEC, params).listOf();
    }

    private static <T> EffectComponent<T> register(String path, Codec<T> codec, boolean client) {
        return register(new ResourceLocation(path), codec, client);
    }

    private static <T> EffectComponent<T> register(ResourceLocation id, Codec<T> codec, boolean client) {
        EffectComponent<T> component = new EffectComponent<>(id, codec, ALL.size(), client);
        ALL.add(component);
        BY_ID.put(id, component);
        return component;
    }

    public static List<EffectComponent<?>> all() {
        return ALL;
    }

    public static EffectComponent<?> byId(ResourceLocation id) {
        return BY_ID.get(id);
    }

    public static final class Effects {
        public static final Effects EMPTY = new Effects(new Object[ALL.size()]);

        private final Object[] values;

        Effects(Object[] values) {
            this.values = values;
        }

        @SuppressWarnings("unchecked")
        public <T> T get(EffectComponent<T> component) {
            return (T) values[component.index()];
        }

        public boolean has(EffectComponent<?> component) {
            return values[component.index()] != null;
        }

        @SuppressWarnings("unchecked")
        public <T> List<T> list(EffectComponent<List<T>> component) {
            Object value = values[component.index()];
            return value == null ? List.of() : (List<T>) value;
        }

        public boolean isEmpty() {
            for (Object value : values) if (value != null) return false;
            return true;
        }
    }

    private static final class EffectsCodec implements Codec<Effects> {
        @Override
        public <T> DataResult<Pair<Effects, T>> decode(DynamicOps<T> ops, T input) {
            return ops.getMap(input).flatMap(map -> decodeMap(ops, map)).map(effects -> Pair.of(effects, input));
        }

        private <T> DataResult<Effects> decodeMap(DynamicOps<T> ops, MapLike<T> map) {
            Object[] values = new Object[ALL.size()];
            List<String> errors = new ArrayList<>();
            map.entries().forEach(entry -> {
                DataResult<String> key = ops.getStringValue(entry.getFirst());
                if (key.error().isPresent()) {
                    errors.add(key.error().get().message());
                    return;
                }
                String name = key.result().orElseThrow();
                ResourceLocation id = ResourceLocation.tryParse(name);
                EffectComponent<?> component = id == null ? null : BY_ID.get(id);
                if (component == null) {
                    errors.add("Unknown enchantment effect component: " + name);
                    return;
                }
                DataResult<?> value = component.codec().parse(ops, entry.getSecond());
                if (value.error().isPresent()) {
                    errors.add(name + ": " + value.error().get().message());
                    return;
                }
                values[component.index()] = value.result().orElseThrow();
            });
            if (!errors.isEmpty()) return DataResult.error(() -> String.join("; ", errors));
            return DataResult.success(new Effects(values));
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <T> DataResult<T> encode(Effects input, DynamicOps<T> ops, T prefix) {
            var builder = ops.mapBuilder();
            for (EffectComponent<?> component : ALL) {
                Object value = input.values[component.index()];
                if (value == null) continue;
                builder.add(ops.createString(component.id().toString()), ((Codec) component.codec()).encodeStart(ops, value));
            }
            return builder.build(prefix);
        }
    }

    public static Stream<EffectComponent<?>> clientComponents() {
        return ALL.stream().filter(EffectComponent::client);
    }
}
