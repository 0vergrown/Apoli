package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

import java.util.Optional;

public record PotionsPredicate(Optional<HolderSet<Potion>> potions, Optional<EffectCollectionPredicate> effects) {
    public static final Codec<PotionsPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("potions", BrewingCodecs.POTIONS).forGetter(PotionsPredicate::potions),
        LoggedOptionalField.strict("effects", EffectCollectionPredicate.CODEC).forGetter(PotionsPredicate::effects)
    ).apply(i, PotionsPredicate::new));

    public boolean matches(ItemStack stack) {
        if (!hasPotionContents(stack)) return false;
        if (potions.isPresent()) {
            Potion potion = PotionUtils.getPotion(stack);
            if (potion == Potions.EMPTY || !potions.get().contains(BuiltInRegistries.POTION.wrapAsHolder(potion))) return false;
        }
        return effects.isEmpty() || effects.get().test(PotionUtils.getMobEffects(stack));
    }

    private static boolean hasPotionContents(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof PotionItem || item instanceof TippedArrowItem) return true;
        CompoundTag tag = stack.getTag();
        return tag != null && (tag.contains(PotionUtils.TAG_POTION) || tag.contains(PotionUtils.TAG_CUSTOM_POTION_EFFECTS)
            || tag.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR));
    }
}
