package dev.overgrown.apoli.enchantment.effects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.EnchantedItemInUse;
import dev.overgrown.apoli.enchantment.TypeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public interface EnchantmentLocationBasedEffect {
    TypeRegistry<EnchantmentLocationBasedEffect> TYPES = new TypeRegistry<>("enchantment location based effect", EnchantmentLocationBasedEffect::codec);
    Codec<EnchantmentLocationBasedEffect> CODEC = TYPES.codec();
    Codec<EnchantmentLocationBasedEffect> LAZY = ExtraCodecs.lazyInitializedCodec(() -> CODEC);

    static void bootstrap() {
        TYPES.register(new ResourceLocation("all_of"), AllOf.CODEC);
        TYPES.register(new ResourceLocation("attribute"), EnchantmentAttributeEffect.CODEC);
        for (ResourceLocation id : EnchantmentEntityEffect.TYPES.ids()) {
            if (id.equals(new ResourceLocation("all_of"))) continue;
            EnchantmentEntityEffect.TYPES.mapCodec(id).ifPresent(codec -> TYPES.register(id, codec));
        }
    }

    void onChangedBlock(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position, boolean becameActive);

    default void onDeactivated(EnchantedItemInUse item, Entity entity, Vec3 position, int enchantmentLevel) {
    }

    MapCodec<? extends EnchantmentLocationBasedEffect> codec();

    record AllOf(List<EnchantmentLocationBasedEffect> effects) implements EnchantmentLocationBasedEffect {
        public static final MapCodec<AllOf> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LAZY.listOf().fieldOf("effects").forGetter(AllOf::effects)
        ).apply(i, AllOf::new));

        @Override
        public void onChangedBlock(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position, boolean becameActive) {
            for (EnchantmentLocationBasedEffect effect : effects) effect.onChangedBlock(level, enchantmentLevel, item, entity, position, becameActive);
        }

        @Override
        public void onDeactivated(EnchantedItemInUse item, Entity entity, Vec3 position, int enchantmentLevel) {
            for (EnchantmentLocationBasedEffect effect : effects) effect.onDeactivated(item, entity, position, enchantmentLevel);
        }

        @Override
        public MapCodec<AllOf> codec() {
            return CODEC;
        }
    }
}
