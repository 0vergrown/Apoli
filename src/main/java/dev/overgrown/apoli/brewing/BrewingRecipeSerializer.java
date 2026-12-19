package dev.overgrown.apoli.brewing;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.Apoli;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Optional;

public final class BrewingRecipeSerializer implements RecipeSerializer<BrewingRecipe> {
    private static final BrewingRecipe UNREADABLE = new BrewingRecipe(
        new PotionIngredient(Ingredient.EMPTY, Optional.empty()),
        new PotionIngredient(Ingredient.EMPTY, Optional.empty()),
        new ItemStackTemplate(Items.POTION.builtInRegistryHolder(), 1, DataComponentPatch.EMPTY));

    private static final StreamCodec<RegistryFriendlyByteBuf, BrewingRecipe> STREAM_CODEC = StreamCodec.of(
        BrewingRecipeSerializer::write, BrewingRecipeSerializer::read);

    @Override
    public MapCodec<BrewingRecipe> codec() {
        return BrewingRecipe.MAP_CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BrewingRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    private static void write(RegistryFriendlyByteBuf buf, BrewingRecipe recipe) {
        RegistryOps<Tag> ops = buf.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag tag = BrewingRecipe.MAP_CODEC.codec().encodeStart(ops, recipe).result().orElseGet(CompoundTag::new);
        ByteBufCodecs.TAG.encode(buf, tag);
    }

    private static BrewingRecipe read(RegistryFriendlyByteBuf buf) {
        Tag tag = ByteBufCodecs.TAG.decode(buf);
        RegistryOps<Tag> ops = buf.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return BrewingRecipe.MAP_CODEC.codec().parse(ops, tag)
            .resultOrPartial(error -> Apoli.LOGGER.debug("[Apoli] Couldn't read a synced brewing recipe: {}", error))
            .orElse(UNREADABLE);
    }
}
