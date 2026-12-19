package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.loot.ModernLootConditions;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

public record ConditionalEffect<T>(T effect, Optional<LootItemCondition> requirements) {
    public static <T> Codec<ConditionalEffect<T>> codec(Codec<T> codec, LootContextParamSet params) {
        return RecordCodecBuilder.create(i -> i.group(
            codec.fieldOf("effect").forGetter(ConditionalEffect::effect),
            LoggedOptionalField.strict("requirements", ModernLootConditions.codec(params)).forGetter(ConditionalEffect::requirements)
        ).apply(i, ConditionalEffect::new));
    }

    public boolean matches(LootContext context) {
        return requirements.isEmpty() || requirements.get().test(context);
    }
}
