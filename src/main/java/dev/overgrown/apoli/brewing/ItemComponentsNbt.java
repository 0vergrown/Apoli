package dev.overgrown.apoli.brewing;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Unit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LazyCodec;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.effects.CustomMobEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ItemComponentsNbt {
    private ItemComponentsNbt() {}

    private static final String CUSTOM_DATA = "custom_data";

    private record EffectDetails(int amplifier, int duration, boolean ambient, boolean showParticles,
                                 Optional<Boolean> showIcon, Optional<EffectDetails> hidden) {}

    private record EffectData(ResourceLocation id, EffectDetails details) {}

    private record PotionContentsData(Optional<ResourceLocation> potion, Optional<Integer> customColor,
                                      List<EffectData> customEffects, Optional<String> customName) {}

    private static final Codec<EffectDetails> DETAILS = new LazyCodec<>(() -> ItemComponentsNbt.DETAILS_MAP.codec());

    private static final MapCodec<EffectDetails> DETAILS_MAP = RecordCodecBuilder.mapCodec(i -> i.group(
        BrewingCodecs.optional("amplifier", Codec.intRange(0, 255), 0).forGetter(EffectDetails::amplifier),
        BrewingCodecs.optional("duration", Codec.INT, 0).forGetter(EffectDetails::duration),
        BrewingCodecs.optional("ambient", Codec.BOOL, false).forGetter(EffectDetails::ambient),
        BrewingCodecs.optional("show_particles", Codec.BOOL, true).forGetter(EffectDetails::showParticles),
        LoggedOptionalField.strict("show_icon", Codec.BOOL).forGetter(EffectDetails::showIcon),
        LoggedOptionalField.strict("hidden_effect", DETAILS).forGetter(EffectDetails::hidden)
    ).apply(i, EffectDetails::new));

    private static final Codec<EffectData> EFFECT = RecordCodecBuilder.create(i -> i.group(
        ResourceLocation.CODEC.fieldOf("id").forGetter(EffectData::id),
        DETAILS_MAP.forGetter(EffectData::details)
    ).apply(i, EffectData::new));

    private static final Codec<PotionContentsData> POTION_CONTENTS_FULL = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("potion", ResourceLocation.CODEC).forGetter(PotionContentsData::potion),
        LoggedOptionalField.strict("custom_color", Codec.INT).forGetter(PotionContentsData::customColor),
        BrewingCodecs.optional("custom_effects", EFFECT.listOf(), List.of()).forGetter(PotionContentsData::customEffects),
        LoggedOptionalField.strict("custom_name", Codec.STRING).forGetter(PotionContentsData::customName)
    ).apply(i, PotionContentsData::new));

    private static final Codec<PotionContentsData> POTION_CONTENTS = Codec.either(ResourceLocation.CODEC, POTION_CONTENTS_FULL)
        .xmap(either -> either.map(id -> new PotionContentsData(Optional.of(id), Optional.empty(), List.of(), Optional.empty()), data -> data),
            Either::right);

    private static final Codec<CompoundTag> CUSTOM_DATA_CODEC = Codec.either(Codec.STRING, CompoundTag.CODEC)
        .comapFlatMap(either -> either.map(ItemComponentsNbt::parseSnbt, DataResult::success), Either::right);

    private static final Codec<Map<ResourceLocation, Integer>> LEVELS = Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(1, 255));

    private static final Codec<Map<ResourceLocation, Integer>> ENCHANTMENTS = Codec.either(
        RecordCodecBuilder.<Map<ResourceLocation, Integer>>create(i -> i.group(
            LEVELS.fieldOf("levels").forGetter(levels -> levels)
        ).apply(i, levels -> levels)), LEVELS).xmap(either -> either.map(levels -> levels, levels -> levels), Either::right);

    private static final Codec<Integer> RGB = Codec.either(Codec.INT, Codec.FLOAT.listOf())
        .comapFlatMap(either -> either.map(DataResult::success, ItemComponentsNbt::rgb), Either::left);

    private static final Codec<Integer> DYED_COLOR = Codec.either(RGB,
        RecordCodecBuilder.<Integer>create(i -> i.group(Codec.INT.fieldOf("rgb").forGetter(rgb -> rgb)).apply(i, rgb -> rgb)))
        .xmap(either -> either.map(rgb -> rgb, rgb -> rgb), Either::left);

    private static final Codec<List<Float>> MODEL_FLOATS = RecordCodecBuilder.create(i -> i.group(
        BrewingCodecs.optional("floats", Codec.FLOAT.listOf(), List.of()).forGetter(floats -> floats)
    ).apply(i, floats -> floats));

    private static final Codec<Either<Integer, List<Float>>> CUSTOM_MODEL_DATA = Codec.either(Codec.INT, MODEL_FLOATS);

    private static final Codec<Integer> NON_NEGATIVE = Codec.intRange(0, Integer.MAX_VALUE);

    public static final Codec<CompoundTag> CODEC = Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH)
        .comapFlatMap(ItemComponentsNbt::translate,
            tag -> Map.<String, Dynamic<?>>of("minecraft:" + CUSTOM_DATA, new Dynamic<>(NbtOps.INSTANCE, tag)));

    private static DataResult<CompoundTag> translate(Map<String, Dynamic<?>> components) {
        CompoundTag out = new CompoundTag();
        List<String> skipped = new ArrayList<>();
        for (Map.Entry<String, Dynamic<?>> entry : components.entrySet()) {
            if (!CUSTOM_DATA.equals(vanillaPath(entry.getKey()))) continue;
            DataResult<CompoundTag> data = CUSTOM_DATA_CODEC.parse(entry.getValue());
            if (data.error().isPresent()) return failed(entry.getKey(), data.error().get().message());
            out.merge(data.result().orElseThrow());
        }
        Component itemName = null;
        for (Map.Entry<String, Dynamic<?>> entry : components.entrySet()) {
            String key = entry.getKey();
            boolean removed = key.startsWith("!");
            ResourceLocation id = ResourceLocation.tryParse(removed ? key.substring(1) : key);
            if (id == null) return DataResult.error(() -> "Not a valid component id: " + key);
            String path = id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? id.getPath() : "";
            if (removed) {
                if (path.equals("brewing_fuel")) {
                    out.put(BrewingFuel.TAG, new CompoundTag());
                } else {
                    skipped.add(key);
                }
                continue;
            }
            Dynamic<?> value = entry.getValue();
            DataResult<Unit> result;
            switch (path) {
                case CUSTOM_DATA -> result = DataResult.success(Unit.INSTANCE);
                case "potion_contents" -> result = POTION_CONTENTS.parse(value).flatMap(data -> writePotionContents(data, out, skipped));
                case "custom_name" -> result = ExtraCodecs.COMPONENT.parse(value).map(name -> {
                    display(out).putString(ItemStack.TAG_DISPLAY_NAME, Component.Serializer.toJson(name));
                    return Unit.INSTANCE;
                });
                case "item_name" -> {
                    DataResult<Component> name = ExtraCodecs.COMPONENT.parse(value);
                    if (name.result().isPresent()) itemName = name.result().get();
                    result = name.map(parsed -> Unit.INSTANCE);
                }
                case "lore" -> result = ExtraCodecs.COMPONENT.listOf().parse(value).map(lines -> {
                    ListTag lore = new ListTag();
                    for (Component line : lines) lore.add(StringTag.valueOf(Component.Serializer.toJson(line)));
                    display(out).put(ItemStack.TAG_LORE, lore);
                    return Unit.INSTANCE;
                });
                case "enchantments" -> result = ENCHANTMENTS.parse(value).flatMap(levels -> writeEnchantments(levels, ItemStack.TAG_ENCH, out));
                case "stored_enchantments" -> result = ENCHANTMENTS.parse(value).flatMap(levels -> writeEnchantments(levels, "StoredEnchantments", out));
                case "brewing_fuel" -> result = BrewingFuel.CODEC.parse(value).flatMap(fuel -> BrewingFuel.CODEC.encodeStart(NbtOps.INSTANCE, fuel))
                    .map(tag -> {
                        out.put(BrewingFuel.TAG, tag);
                        return Unit.INSTANCE;
                    });
                case "damage" -> result = NON_NEGATIVE.parse(value).map(damage -> {
                    out.putInt(ItemStack.TAG_DAMAGE, damage);
                    return Unit.INSTANCE;
                });
                case "repair_cost" -> result = NON_NEGATIVE.parse(value).map(cost -> {
                    out.putInt("RepairCost", cost);
                    return Unit.INSTANCE;
                });
                case "unbreakable" -> {
                    out.putBoolean("Unbreakable", true);
                    result = DataResult.success(Unit.INSTANCE);
                }
                case "dyed_color" -> result = DYED_COLOR.parse(value).map(color -> {
                    display(out).putInt(ItemStack.TAG_COLOR, color & 0xFFFFFF);
                    return Unit.INSTANCE;
                });
                case "custom_model_data" -> result = CUSTOM_MODEL_DATA.parse(value).map(data -> {
                    Optional<Integer> model = data.map(Optional::of, floats -> floats.isEmpty() ? Optional.empty() : Optional.of((int) floats.get(0).floatValue()));
                    if (model.isPresent()) {
                        out.putInt("CustomModelData", model.get());
                    } else {
                        skipped.add(key);
                    }
                    return Unit.INSTANCE;
                });
                default -> {
                    skipped.add(key);
                    result = DataResult.success(Unit.INSTANCE);
                }
            }
            if (result.error().isPresent()) return failed(key, result.error().get().message());
        }
        if (itemName != null && !display(out).contains(ItemStack.TAG_DISPLAY_NAME, Tag.TAG_STRING)) {
            display(out).putString(ItemStack.TAG_DISPLAY_NAME,
                Component.Serializer.toJson(itemName.copy().withStyle(style -> style.withItalic(false))));
        }
        if (out.contains(ItemStack.TAG_DISPLAY, Tag.TAG_COMPOUND) && out.getCompound(ItemStack.TAG_DISPLAY).isEmpty()) {
            out.remove(ItemStack.TAG_DISPLAY);
        }
        if (!skipped.isEmpty()) {
            String where = LoggedOptionalField.context();
            Apoli.LOGGER.warn("[Apoli] {}: the item components {} have no 1.20.1 form, so they were left out.",
                where == null ? "An item" : where, skipped);
        }
        return DataResult.success(out);
    }

    private static String vanillaPath(String key) {
        ResourceLocation id = ResourceLocation.tryParse(key);
        return id != null && id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? id.getPath() : "";
    }

    private static <A> DataResult<A> failed(String key, String message) {
        return DataResult.error(() -> "Component " + key + ": " + message);
    }

    private static CompoundTag display(CompoundTag out) {
        if (!out.contains(ItemStack.TAG_DISPLAY, Tag.TAG_COMPOUND)) out.put(ItemStack.TAG_DISPLAY, new CompoundTag());
        return out.getCompound(ItemStack.TAG_DISPLAY);
    }

    private static DataResult<Unit> writePotionContents(PotionContentsData data, CompoundTag out, List<String> skipped) {
        if (data.potion().isPresent()) {
            ResourceLocation potion = data.potion().get();
            if (!BuiltInRegistries.POTION.containsKey(potion)) return DataResult.error(() -> "Unknown potion: " + potion);
            out.putString(PotionUtils.TAG_POTION, potion.toString());
        }
        data.customColor().ifPresent(color -> out.putInt(PotionUtils.TAG_CUSTOM_POTION_COLOR, color));
        if (!data.customEffects().isEmpty()) {
            ListTag effects = new ListTag();
            for (EffectData effect : data.customEffects()) {
                MobEffect mobEffect = BuiltInRegistries.MOB_EFFECT.get(effect.id());
                if (mobEffect == null) return DataResult.error(() -> "Unknown effect: " + effect.id());
                CompoundTag tag = new CompoundTag();
                if (mobEffect instanceof CustomMobEffect) tag.putString(CustomMobEffect.NBT_ID, effect.id().toString());
                tag.putInt("Id", MobEffect.getId(mobEffect));
                writeDetails(tag, effect.details());
                effects.add(tag);
            }
            out.put(PotionUtils.TAG_CUSTOM_POTION_EFFECTS, effects);
        }
        if (data.customName().isPresent()) skipped.add("minecraft:potion_contents custom_name");
        return DataResult.success(Unit.INSTANCE);
    }

    private static void writeDetails(CompoundTag tag, EffectDetails details) {
        tag.putByte("Amplifier", (byte) details.amplifier());
        tag.putInt("Duration", details.duration());
        tag.putBoolean("Ambient", details.ambient());
        tag.putBoolean("ShowParticles", details.showParticles());
        tag.putBoolean("ShowIcon", details.showIcon().orElse(details.showParticles()));
        if (details.hidden().isPresent()) {
            CompoundTag hidden = new CompoundTag();
            writeDetails(hidden, details.hidden().get());
            tag.put("HiddenEffect", hidden);
        }
    }

    private static DataResult<Unit> writeEnchantments(Map<ResourceLocation, Integer> levels, String key, CompoundTag out) {
        ListTag list = new ListTag();
        for (Map.Entry<ResourceLocation, Integer> entry : levels.entrySet()) {
            ResourceLocation enchantment = entry.getKey();
            if (!BuiltInRegistries.ENCHANTMENT.containsKey(enchantment)) return DataResult.error(() -> "Unknown enchantment: " + enchantment);
            list.add(EnchantmentHelper.storeEnchantment(enchantment, entry.getValue()));
        }
        out.put(key, list);
        return DataResult.success(Unit.INSTANCE);
    }

    private static DataResult<CompoundTag> parseSnbt(String snbt) {
        try {
            return DataResult.success(TagParser.parseTag(snbt));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "Not valid SNBT: " + e.getMessage());
        }
    }

    private static DataResult<Integer> rgb(List<Float> channels) {
        if (channels.size() != 3) return DataResult.error(() -> "A color list needs 3 numbers, not " + channels.size());
        int red = Mth.clamp(Mth.floor(channels.get(0) * 255.0F), 0, 255);
        int green = Mth.clamp(Mth.floor(channels.get(1) * 255.0F), 0, 255);
        int blue = Mth.clamp(Mth.floor(channels.get(2) * 255.0F), 0, 255);
        return DataResult.success(red << 16 | green << 8 | blue);
    }
}
