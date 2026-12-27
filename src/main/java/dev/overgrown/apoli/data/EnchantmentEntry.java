package dev.overgrown.apoli.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;

public record EnchantmentEntry(EnchantmentLevels enchantment, Expression level) {

    public static final Codec<EnchantmentEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
        IdCodecs.ID.fieldOf("enchantment").xmap(EnchantmentLevels::of, EnchantmentLevels::id)
            .forGetter(EnchantmentEntry::enchantment),
        LoggedOptionalField.of("level", Expression.INT_OR_EXPR, Expression.constant(1)).forGetter(EnchantmentEntry::level)
    ).apply(i, EnchantmentEntry::new));
}
