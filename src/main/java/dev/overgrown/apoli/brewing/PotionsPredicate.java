package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.CollectionPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.Optional;

public record PotionsPredicate(Optional<HolderSet<Potion>> potions,
                               Optional<CollectionPredicate<MobEffectInstance, EffectsPredicate>> effects) {
    public static final Codec<PotionsPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        RegistryCodecs.homogeneousList(Registries.POTION).optionalFieldOf("potions").forGetter(PotionsPredicate::potions),
        CollectionPredicate.<MobEffectInstance, EffectsPredicate>codec(EffectsPredicate.CODEC).optionalFieldOf("effects").forGetter(PotionsPredicate::effects)
    ).apply(i, PotionsPredicate::new));

    public boolean matches(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && matches(contents);
    }

    public boolean matches(PotionContents contents) {
        if (potions.isPresent()) {
            Optional<Holder<Potion>> potion = contents.potion();
            if (potion.isEmpty() || !potions.get().contains(potion.get())) return false;
        }
        return effects.isEmpty() || effects.get().test(contents.getAllEffects());
    }
}
