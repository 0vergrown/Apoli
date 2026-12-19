package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record ItemStackTemplate(Item item, int count, @Nullable CompoundTag tag) {
    private static final Codec<Item> ITEM = BuiltInRegistries.ITEM.byNameCodec().flatXmap(
        item -> item == Items.AIR ? DataResult.error(() -> "Item must not be minecraft:air") : DataResult.success(item),
        DataResult::success);

    private static final Codec<ItemStackTemplate> FULL = RecordCodecBuilder.create(i -> i.group(
        ITEM.fieldOf("id").forGetter(ItemStackTemplate::item),
        BrewingCodecs.optional("count", Codec.intRange(1, 99), 1).forGetter(ItemStackTemplate::count),
        LoggedOptionalField.strict("components", ItemComponentsNbt.CODEC).forGetter(template -> Optional.ofNullable(template.tag()))
    ).apply(i, (item, count, tag) -> new ItemStackTemplate(item, count, tag.orElse(null))));

    public static final Codec<ItemStackTemplate> CODEC = Codec.PASSTHROUGH.comapFlatMap(ItemStackTemplate::decode,
        template -> new Dynamic<>(JsonOps.INSTANCE, FULL.encodeStart(JsonOps.INSTANCE, template).result().orElseThrow()));

    private static DataResult<ItemStackTemplate> decode(Dynamic<?> dynamic) {
        if (dynamic.asString().result().isPresent()) {
            return ITEM.parse(dynamic).map(item -> new ItemStackTemplate(item, 1, null));
        }
        return FULL.parse(dynamic);
    }

    public ItemStack create() {
        return create(true);
    }

    public ItemStack create(boolean logErrors) {
        ItemStack stack = new ItemStack(item, count);
        if (tag != null) stack.setTag(tag.copy());
        if (stack.getCount() <= stack.getMaxStackSize()) return stack;
        if (logErrors) {
            Apoli.LOGGER.warn("Can't create item stack with properties {}, error: Item stack with stack size of {} was larger than maximum: {}",
                this, stack.getCount(), stack.getMaxStackSize());
        }
        return ItemStack.EMPTY;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeId(BuiltInRegistries.ITEM, item);
        buf.writeVarInt(count);
        buf.writeNbt(tag);
    }

    public static ItemStackTemplate read(FriendlyByteBuf buf) {
        Item item = buf.readById(BuiltInRegistries.ITEM);
        int count = buf.readVarInt();
        CompoundTag tag = buf.readNbt();
        return new ItemStackTemplate(item == null ? Items.POTION : item, count, tag);
    }
}
