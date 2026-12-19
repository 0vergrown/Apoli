package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

public final class ApoliEnchantmentEffects {
    private ApoliEnchantmentEffects() {}

    public static final ResourceLocation APPLY_EXHAUSTION = ResourceLocation.withDefaultNamespace("apply_exhaustion");
    public static final ResourceLocation APPLY_IMPULSE = ResourceLocation.withDefaultNamespace("apply_impulse");
    public static final ResourceLocation CHANGE_ITEM_DAMAGE = ResourceLocation.withDefaultNamespace("change_item_damage");
    public static final ResourceLocation EXPONENTIAL = ResourceLocation.withDefaultNamespace("exponential");
    public static final ResourceLocation EXPONENT = ResourceLocation.withDefaultNamespace("exponent");
    public static final ResourceLocation POST_PIERCING_ATTACK_ID = ResourceLocation.withDefaultNamespace("post_piercing_attack");
    public static final ResourceLocation POWERS_ID = Apoli.id("powers");

    public static DataComponentType<List<ConditionalEffect<EnchantmentEntityEffect>>> POST_PIERCING_ATTACK;
    public static DataComponentType<EnchantmentPowers> POWERS;

    public static DataComponentType<List<ConditionalEffect<EnchantmentEntityEffect>>> createPostPiercingAttack() {
        return DataComponentType.<List<ConditionalEffect<EnchantmentEntityEffect>>>builder()
            .persistent(ConditionalEffect.codec(EnchantmentEntityEffect.CODEC, LootContextParamSets.ENCHANTED_DAMAGE).listOf())
            .build();
    }

    public static DataComponentType<EnchantmentPowers> createPowers() {
        return DataComponentType.<EnchantmentPowers>builder().persistent(EnchantmentPowers.CODEC).build();
    }

    public static void register(RegisterEvent event) {
        event.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, helper -> {
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE, helper, APPLY_EXHAUSTION, ApplyExhaustion.CODEC);
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE, helper, APPLY_IMPULSE, ApplyEntityImpulse.CODEC);
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE, helper, CHANGE_ITEM_DAMAGE, ChangeItemDamage.CODEC);
        });
        event.register(Registries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE, helper -> {
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE, helper, APPLY_EXHAUSTION, ApplyExhaustion.CODEC);
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE, helper, APPLY_IMPULSE, ApplyEntityImpulse.CODEC);
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE, helper, CHANGE_ITEM_DAMAGE, ChangeItemDamage.CODEC);
        });
        event.register(Registries.ENCHANTMENT_VALUE_EFFECT_TYPE, helper ->
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_VALUE_EFFECT_TYPE, helper, EXPONENTIAL, ScaleExponentially.CODEC));
        event.register(Registries.ENCHANTMENT_LEVEL_BASED_VALUE_TYPE, helper ->
            registerIfAbsent(BuiltInRegistries.ENCHANTMENT_LEVEL_BASED_VALUE_TYPE, helper, EXPONENT, ExponentValue.CODEC));
        event.register(Registries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, helper -> {
            if (!BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE.containsKey(POST_PIERCING_ATTACK_ID)) {
                POST_PIERCING_ATTACK = createPostPiercingAttack();
                helper.register(POST_PIERCING_ATTACK_ID, POST_PIERCING_ATTACK);
            }
            POWERS = createPowers();
            helper.register(POWERS_ID, POWERS);
        });
    }

    private static <T, V extends T> void registerIfAbsent(Registry<T> registry, RegisterEvent.RegisterHelper<T> helper, ResourceLocation id, V value) {
        if (!registry.containsKey(id)) helper.register(id, value);
    }
}
