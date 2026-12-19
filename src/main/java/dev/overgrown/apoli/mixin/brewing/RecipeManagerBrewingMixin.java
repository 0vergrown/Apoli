package dev.overgrown.apoli.mixin.brewing;

import dev.overgrown.apoli.brewing.BrewingRecipes;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerBrewingMixin {
    @Inject(method = {
        "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        "replaceRecipes(Ljava/lang/Iterable;)V"
    }, at = @At("TAIL"))
    private void apoli$indexBrewingRecipes(CallbackInfo ci) {
        BrewingRecipes.rebuild((RecipeManager) (Object) this);
    }
}
