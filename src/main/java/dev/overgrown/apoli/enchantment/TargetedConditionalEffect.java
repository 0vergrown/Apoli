package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.loot.ModernLootConditions;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

public record TargetedConditionalEffect<T>(EnchantmentTarget enchanted, EnchantmentTarget affected, T effect,
                                           Optional<LootItemCondition> requirements) {
    public static <S> Codec<TargetedConditionalEffect<S>> codec(Codec<S> codec, LootContextParamSet params) {
        return RecordCodecBuilder.create(i -> i.group(
            EnchantmentTarget.CODEC.fieldOf("enchanted").forGetter(TargetedConditionalEffect::enchanted),
            EnchantmentTarget.CODEC.fieldOf("affected").forGetter(TargetedConditionalEffect::affected),
            codec.fieldOf("effect").forGetter(TargetedConditionalEffect::effect),
            LoggedOptionalField.strict("requirements", ModernLootConditions.codec(params)).forGetter(TargetedConditionalEffect::requirements)
        ).apply(i, TargetedConditionalEffect::new));
    }

    public static <S> Codec<TargetedConditionalEffect<S>> equipmentDropsCodec(Codec<S> codec, LootContextParamSet params) {
        return RecordCodecBuilder.create(i -> i.group(
            ExtraCodecs.validate(EnchantmentTarget.CODEC, target -> target != EnchantmentTarget.DAMAGING_ENTITY
                ? DataResult.success(target)
                : DataResult.error(() -> "enchanted must be attacker or victim")).fieldOf("enchanted").forGetter(TargetedConditionalEffect::enchanted),
            codec.fieldOf("effect").forGetter(TargetedConditionalEffect::effect),
            LoggedOptionalField.strict("requirements", ModernLootConditions.codec(params)).forGetter(TargetedConditionalEffect::requirements)
        ).apply(i, (enchanted, effect, requirements) -> new TargetedConditionalEffect<>(enchanted, EnchantmentTarget.VICTIM, effect, requirements)));
    }

    public boolean matches(LootContext context) {
        return requirements.isEmpty() || requirements.get().test(context);
    }
}
