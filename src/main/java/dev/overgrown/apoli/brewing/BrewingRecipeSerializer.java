package dev.overgrown.apoli.brewing;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class BrewingRecipeSerializer implements RecipeSerializer<BrewingRecipe> {
    @Override
    public BrewingRecipe fromJson(ResourceLocation id, JsonObject json) {
        boolean ownContext = LoggedOptionalField.context() == null;
        if (ownContext) LoggedOptionalField.setContext(id);
        try {
            DataResult<BrewingRecipe.Definition> result = BrewingRecipe.Definition.CODEC.parse(JsonOps.INSTANCE, json);
            if (result.error().isPresent()) throw new JsonSyntaxException(result.error().get().message());
            return new BrewingRecipe(id, result.result().orElseThrow());
        } finally {
            if (ownContext) LoggedOptionalField.clearContext();
        }
    }

    @Override
    public BrewingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
        PotionIngredient input = PotionIngredient.read(buf);
        PotionIngredient reagent = PotionIngredient.read(buf);
        ItemStackTemplate output = ItemStackTemplate.read(buf);
        return new BrewingRecipe(id, new BrewingRecipe.Definition(input, reagent, output));
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf, BrewingRecipe recipe) {
        recipe.input().write(buf);
        recipe.reagent().write(buf);
        recipe.output().write(buf);
    }
}
