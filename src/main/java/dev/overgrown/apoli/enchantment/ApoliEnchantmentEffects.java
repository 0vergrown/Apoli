package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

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

    public static void register() {
        registerEntityEffect(APPLY_EXHAUSTION, ApplyExhaustion.CODEC);
        registerEntityEffect(APPLY_IMPULSE, ApplyEntityImpulse.CODEC);
        registerEntityEffect(CHANGE_ITEM_DAMAGE, ChangeItemDamage.CODEC);
        if (!BuiltInRegistries.ENCHANTMENT_VALUE_EFFECT_TYPE.containsKey(EXPONENTIAL)) {
            Registry.register(BuiltInRegistries.ENCHANTMENT_VALUE_EFFECT_TYPE, EXPONENTIAL, ScaleExponentially.CODEC);
        }
        if (!BuiltInRegistries.ENCHANTMENT_LEVEL_BASED_VALUE_TYPE.containsKey(EXPONENT)) {
            Registry.register(BuiltInRegistries.ENCHANTMENT_LEVEL_BASED_VALUE_TYPE, EXPONENT, ExponentValue.CODEC);
        }
        if (!BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE.containsKey(POST_PIERCING_ATTACK_ID)) {
            POST_PIERCING_ATTACK = Registry.register(BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, POST_PIERCING_ATTACK_ID, createPostPiercingAttack());
        }
        POWERS = Registry.register(BuiltInRegistries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, POWERS_ID, createPowers());
    }

    private static void registerEntityEffect(ResourceLocation id, MapCodec<? extends EnchantmentEntityEffect> codec) {
        if (!BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE.containsKey(id)) {
            Registry.register(BuiltInRegistries.ENCHANTMENT_ENTITY_EFFECT_TYPE, id, codec);
        }
        if (!BuiltInRegistries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE.containsKey(id)) {
            Registry.register(BuiltInRegistries.ENCHANTMENT_LOCATION_BASED_EFFECT_TYPE, id, codec);
        }
    }
}
