package dev.overgrown.apoli.mixin.brewing;

import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.item.alchemy.PotionBrewing$Mix")
public interface PotionBrewingMixAccessor {
    @Accessor("from")
    Holder<?> apoli$from();

    @Accessor("ingredient")
    Ingredient apoli$ingredient();

    @Accessor("to")
    Holder<?> apoli$to();
}
