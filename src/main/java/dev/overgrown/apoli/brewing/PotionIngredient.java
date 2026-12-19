package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.core.HolderSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Optional;
import java.util.function.Predicate;

public record PotionIngredient(Ingredient ingredient, Optional<PotionsPredicate> potions) implements Predicate<ItemStack> {
    public static final PotionsPredicate NEVER = new PotionsPredicate(Optional.of(HolderSet.<Potion>direct()), Optional.empty());

    public static final Codec<PotionIngredient> CODEC = RecordCodecBuilder.create(i -> i.group(
        BrewingCodecs.INGREDIENT.fieldOf("item").forGetter(PotionIngredient::ingredient),
        LoggedOptionalField.strict("potion_contents", PotionsPredicate.CODEC).forGetter(PotionIngredient::potions)
    ).apply(i, PotionIngredient::new));

    @Override
    public boolean test(ItemStack stack) {
        return ingredient.test(stack) && (potions.isEmpty() || potions.get().matches(stack));
    }

    public void write(FriendlyByteBuf buf) {
        ingredient.toNetwork(buf);
        buf.writeBoolean(potions.isPresent());
        if (potions.isEmpty()) return;
        Tag tag = PotionsPredicate.CODEC.encodeStart(NbtOps.INSTANCE, potions.get()).result().orElse(null);
        buf.writeNbt(tag instanceof CompoundTag compound ? compound : null);
    }

    public static PotionIngredient read(FriendlyByteBuf buf) {
        Ingredient ingredient = Ingredient.fromNetwork(buf);
        if (!buf.readBoolean()) return new PotionIngredient(ingredient, Optional.empty());
        CompoundTag tag = buf.readNbt();
        PotionsPredicate potions = tag == null ? NEVER : PotionsPredicate.CODEC.parse(NbtOps.INSTANCE, tag)
            .resultOrPartial(error -> Apoli.LOGGER.debug("[Apoli] Couldn't read a synced brewing potion test: {}", error))
            .orElse(NEVER);
        return new PotionIngredient(ingredient, Optional.of(potions));
    }
}
