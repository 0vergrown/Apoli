package dev.overgrown.apoli.enchantment.loot;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public record ModernDamageSourcePredicate(List<TagTest> tags, Optional<ModernEntityPredicate> directEntity,
                                          Optional<ModernEntityPredicate> sourceEntity, Optional<Boolean> isDirect) {
    public static final Codec<ModernDamageSourcePredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("tags", TagTest.CODEC.listOf(), List.of()).forGetter(ModernDamageSourcePredicate::tags),
        LoggedOptionalField.strict("direct_entity", ModernEntityPredicate.LAZY).forGetter(ModernDamageSourcePredicate::directEntity),
        LoggedOptionalField.strict("source_entity", ModernEntityPredicate.LAZY).forGetter(ModernDamageSourcePredicate::sourceEntity),
        LoggedOptionalField.strict("is_direct", Codec.BOOL).forGetter(ModernDamageSourcePredicate::isDirect)
    ).apply(i, ModernDamageSourcePredicate::new));

    public boolean matches(ServerLevel level, Vec3 position, DamageSource source) {
        for (TagTest tag : tags) {
            if (source.is(tag.tag()) != tag.expected()) return false;
        }
        if (directEntity.isPresent() && !directEntity.get().matches(level, position, source.getDirectEntity())) return false;
        if (sourceEntity.isPresent() && !sourceEntity.get().matches(level, position, source.getEntity())) return false;
        return isDirect.isEmpty() || isDirect.get() == !source.isIndirect();
    }

    public record TagTest(TagKey<DamageType> tag, boolean expected) {
        public static final Codec<TagTest> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.xmap(id -> TagKey.create(Registries.DAMAGE_TYPE, id), TagKey::location).fieldOf("id").forGetter(TagTest::tag),
            Codec.BOOL.fieldOf("expected").forGetter(TagTest::expected)
        ).apply(i, TagTest::new));
    }
}
