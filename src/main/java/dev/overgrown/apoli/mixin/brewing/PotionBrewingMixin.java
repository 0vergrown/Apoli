package dev.overgrown.apoli.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.brewing.BrewingRecipe;
import dev.overgrown.apoli.brewing.BrewingRecipes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PotionBrewing.class)
public abstract class PotionBrewingMixin {
    @ModifyReturnValue(method = "isIngredient", at = @At("RETURN"))
    private static boolean apoli$recipeReagent(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return original || BrewingRecipes.isReagent(stack);
    }

    @ModifyReturnValue(method = "hasMix", at = @At("RETURN"))
    private static boolean apoli$recipeMix(boolean original, @Local(argsOnly = true, ordinal = 0) ItemStack input,
                                           @Local(argsOnly = true, ordinal = 1) ItemStack reagent) {
        return original || BrewingRecipes.find(input, reagent) != null;
    }

    @Inject(method = "mix", at = @At("HEAD"), cancellable = true)
    private static void apoli$mixRecipes(ItemStack reagent, ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
        if (input.isEmpty()) return;
        BrewingRecipe recipe = BrewingRecipes.find(input, reagent);
        if (recipe != null) cir.setReturnValue(recipe.output().create());
    }

    @WrapOperation(method = "mix", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/alchemy/PotionUtils;setPotion(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/alchemy/Potion;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack apoli$keepTag(ItemStack result, Potion potion, Operation<ItemStack> original,
                                          @Local(argsOnly = true, ordinal = 1) ItemStack input) {
        CompoundTag tag = input.getTag();
        if (tag != null && !result.isEmpty()) result.setTag(tag.copy());
        return original.call(result, potion);
    }
}
