package dev.overgrown.apoli.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.brewing.BrewingRecipe;
import dev.overgrown.apoli.brewing.BrewingRecipes;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(PotionBrewing.class)
public abstract class PotionBrewingMixin {
    @Shadow @Final private List<?> containerMixes;

    @ModifyReturnValue(method = "isIngredient", at = @At("RETURN"))
    private boolean apoli$recipeReagent(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return original || BrewingRecipes.isReagent(stack);
    }

    @ModifyReturnValue(method = "isInput", at = @At("RETURN"))
    private boolean apoli$recipeInput(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return original || BrewingRecipes.isPotionInput(stack);
    }

    @ModifyReturnValue(method = "hasMix", at = @At("RETURN"))
    private boolean apoli$recipeMix(boolean original, @Local(argsOnly = true, ordinal = 0) ItemStack input,
                                    @Local(argsOnly = true, ordinal = 1) ItemStack reagent) {
        return original || BrewingRecipes.find(input, reagent) != null;
    }

    @Inject(method = "mix", at = @At("HEAD"), cancellable = true)
    private void apoli$mixRecipes(ItemStack reagent, ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
        if (input.isEmpty()) return;
        BrewingRecipe recipe = BrewingRecipes.find(input, reagent);
        if (recipe != null) {
            cir.setReturnValue(recipe.output().create());
            return;
        }
        PotionContents contents = input.get(DataComponents.POTION_CONTENTS);
        if (contents == null || contents.potion().isPresent() || contents.customEffects().isEmpty()) return;
        for (Object entry : containerMixes) {
            PotionBrewingMixAccessor mix = (PotionBrewingMixAccessor) entry;
            if (input.getItemHolder().equals(mix.apoli$from()) && mix.apoli$ingredient().test(reagent)) {
                cir.setReturnValue(input.transmuteCopy((Item) mix.apoli$to().value(), 1));
                return;
            }
        }
    }

    @WrapOperation(method = "mix", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/alchemy/PotionContents;createItemStack(Lnet/minecraft/world/item/Item;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack apoli$keepComponents(Item item, Holder<Potion> potion, Operation<ItemStack> original,
                                           @Local(argsOnly = true, ordinal = 1) ItemStack input) {
        ItemStack result = original.call(item, potion);
        if (result.isEmpty() || input.isEmpty()) return result;
        ItemStack kept = input.transmuteCopy(item, 1);
        kept.set(DataComponents.POTION_CONTENTS, input.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).withPotion(potion));
        return kept;
    }
}
