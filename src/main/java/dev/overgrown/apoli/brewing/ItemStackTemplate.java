package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public record ItemStackTemplate(Holder<Item> item, int count, DataComponentPatch components) {
    public static final MapCodec<ItemStackTemplate> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ItemStack.ITEM_NON_AIR_CODEC.fieldOf("id").forGetter(ItemStackTemplate::item),
        ExtraCodecs.intRange(1, 99).optionalFieldOf("count", 1).forGetter(ItemStackTemplate::count),
        DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY).forGetter(ItemStackTemplate::components)
    ).apply(i, ItemStackTemplate::new));

    public static final Codec<ItemStackTemplate> CODEC = Codec.withAlternative(MAP_CODEC.codec(),
        ItemStack.ITEM_NON_AIR_CODEC.xmap(item -> new ItemStackTemplate(item, 1, DataComponentPatch.EMPTY), ItemStackTemplate::item));

    public ItemStack create() {
        return create(true);
    }

    public ItemStack create(boolean logErrors) {
        ItemStack stack = new ItemStack(item, count, components);
        DataResult<Unit> valid = ItemStack.validateComponents(stack.getComponents());
        String error = valid.error().map(DataResult.Error::message).orElse(null);
        if (error == null && stack.getCount() > stack.getMaxStackSize()) {
            error = "Item stack with stack size of " + stack.getCount() + " was larger than maximum: " + stack.getMaxStackSize();
        }
        if (error == null) return stack;
        if (logErrors) Apoli.LOGGER.warn("Can't create item stack with properties {}, error: {}", this, error);
        return ItemStack.EMPTY;
    }
}
