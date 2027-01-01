package dev.overgrown.apoli.answer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;

public final class AttributeQuestions {
    private AttributeQuestions() {}

    public static KnownBy knownBy(ResourceLocation id) {
        Attribute attribute = BuiltInRegistries.ATTRIBUTE.get(id);
        return attribute == null || attribute.isClientSyncable() ? KnownBy.EVERYONE : KnownBy.SERVER;
    }
}
