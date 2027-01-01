package dev.overgrown.apoli.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class MobLimbs {
    private static final String FILE = "/data/apoli/mob_limbs.json";
    private static final int STRAIGHT = 9;
    private static final int SLANTED = 12;

    private static final Codec<float[]> PART = Codec.FLOAT.listOf().comapFlatMap(MobLimbs::numbers, part -> List.of());

    private static final Codec<EntityLimbs> SHAPE = RecordCodecBuilder.create(instance -> instance.group(
        PART.listOf().optionalFieldOf("head", List.of()).forGetter(shape -> List.of()),
        PART.listOf().optionalFieldOf("body", List.of()).forGetter(shape -> List.of()),
        PART.listOf().optionalFieldOf("right_arm", List.of()).forGetter(shape -> List.of()),
        PART.listOf().optionalFieldOf("left_arm", List.of()).forGetter(shape -> List.of()),
        PART.listOf().optionalFieldOf("right_leg", List.of()).forGetter(shape -> List.of()),
        PART.listOf().optionalFieldOf("left_leg", List.of()).forGetter(shape -> List.of()),
        Codec.BOOL.optionalFieldOf("lying", false).forGetter(shape -> false),
        Codec.FLOAT.optionalFieldOf("head_yaw", 1.0F).forGetter(shape -> 1.0F),
        Codec.FLOAT.optionalFieldOf("head_pitch", 1.0F).forGetter(shape -> 1.0F)
    ).apply(instance, MobLimbs::shape));

    private record Entry(Optional<EntityLimbs> adult, Optional<EntityLimbs> baby, float size) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SHAPE.optionalFieldOf("adult").forGetter(Entry::adult),
            SHAPE.optionalFieldOf("baby").forGetter(Entry::baby),
            Codec.FLOAT.optionalFieldOf("size", 0.0F).forGetter(Entry::size)
        ).apply(instance, Entry::new));
    }

    private static final Map<EntityType<?>, Entry> SHAPES = read();

    private MobLimbs() {}

    @Nullable
    static EntityLimbs of(LivingEntity entity) {
        Entry entry = SHAPES.get(entity.getType());
        if (entry == null) return null;
        return (entity.isBaby() && entry.baby.isPresent() ? entry.baby : entry.adult).orElse(null);
    }

    static float sizeOf(EntityType<?> type) {
        Entry entry = SHAPES.get(type);
        return entry == null ? 0.0F : entry.size;
    }

    private static DataResult<float[]> numbers(List<Float> list) {
        if (list.size() != STRAIGHT && list.size() != SLANTED) {
            return DataResult.error(() -> "a limb needs " + STRAIGHT + " or " + SLANTED + " numbers");
        }
        float[] part = new float[list.size()];
        for (int i = 0; i < part.length; i++) part[i] = list.get(i);
        return DataResult.success(part);
    }

    private static EntityLimbs shape(List<float[]> head, List<float[]> body, List<float[]> rightArm, List<float[]> leftArm,
                                     List<float[]> rightLeg, List<float[]> leftLeg, boolean lying, float headYaw,
                                     float headPitch) {
        List<List<float[]>> limbs = List.of(head, body, rightArm, leftArm, rightLeg, leftLeg);
        float[][][] parts = new float[limbs.size()][][];
        for (int limb = 0; limb < parts.length; limb++) parts[limb] = limbs.get(limb).toArray(new float[0][]);
        return EntityLimbs.measured(parts, lying, headYaw, headPitch);
    }

    private static Map<EntityType<?>, Entry> read() {
        Map<EntityType<?>, Entry> shapes = new IdentityHashMap<>();
        try (InputStream stream = MobLimbs.class.getResourceAsStream(FILE)) {
            if (stream == null) throw new IOException("not in the jar");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                Codec.unboundedMap(ResourceLocation.CODEC, Entry.CODEC).parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> Apoli.LOGGER.error("Couldn't read the limbs of mobs: {}", error))
                    .ifPresent(found -> found.forEach((id, entry) ->
                        BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(type -> shapes.put(type, entry))));
            }
        } catch (IOException e) {
            Apoli.LOGGER.error("Couldn't read the limbs of mobs", e);
        }
        return shapes;
    }
}
