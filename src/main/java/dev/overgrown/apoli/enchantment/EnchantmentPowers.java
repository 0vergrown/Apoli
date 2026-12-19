package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public record EnchantmentPowers(List<ResourceLocation> powers, Map<Integer, List<ResourceLocation>> levelPowers, int[] levels,
                                List<List<ResourceLocation>> tiers) {
    private static final Codec<List<ResourceLocation>> ID_LIST = ResourceLocation.CODEC.listOf();
    private static final Codec<Integer> LEVEL_KEY = Codec.STRING.comapFlatMap(EnchantmentPowers::parseLevel, String::valueOf);

    private static final Codec<EnchantmentPowers> OBJECT_CODEC = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("powers", ID_LIST, List.of()).forGetter(EnchantmentPowers::powers),
        LoggedOptionalField.strict("level_powers", Codec.unboundedMap(LEVEL_KEY, ID_LIST), Map.of()).forGetter(EnchantmentPowers::levelPowers)
    ).apply(i, EnchantmentPowers::of));

    public static final Codec<EnchantmentPowers> CODEC = Codec.either(ID_LIST, OBJECT_CODEC).xmap(
        either -> either.map(list -> of(list, Map.of()), powers -> powers),
        powers -> powers.levelPowers().isEmpty() ? Either.left(powers.powers()) : Either.right(powers));

    public static EnchantmentPowers of(List<ResourceLocation> powers, Map<Integer, List<ResourceLocation>> levelPowers) {
        int[] levels = levelPowers.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        List<List<ResourceLocation>> tiers = Arrays.stream(levels).mapToObj(level -> List.copyOf(levelPowers.get(level))).toList();
        return new EnchantmentPowers(List.copyOf(powers), Map.copyOf(levelPowers), levels, tiers);
    }

    public List<ResourceLocation> at(int level) {
        List<ResourceLocation> found = powers;
        for (int i = 0; i < levels.length && levels[i] <= level; i++) found = tiers.get(i);
        return found;
    }

    private static DataResult<Integer> parseLevel(String key) {
        try {
            int level = Integer.parseInt(key);
            if (level >= 1 && level <= 255) return DataResult.success(level);
        } catch (NumberFormatException ignored) {
        }
        return DataResult.error(() -> "Enchantment level keys must be whole numbers from 1 to 255, not '" + key + "'");
    }
}
