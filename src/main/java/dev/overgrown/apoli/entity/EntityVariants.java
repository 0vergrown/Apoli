package dev.overgrown.apoli.entity;

import dev.overgrown.apoli.mixin.flag.CatCollarInvoker;
import dev.overgrown.apoli.mixin.flag.WolfCollarInvoker;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.VariantHolder;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class EntityVariants {
    private EntityVariants() {}

    private static final String NEXT = "next";
    private static final String PREVIOUS = "previous";
    private static final String RANDOM = "random";
    private static final DyeColor[] COLORS = DyeColor.values();

    public static void setVariant(Entity entity, String value) {
        if (!(entity instanceof VariantHolder<?> holder)) return;
        Object current = holder.getVariant();
        List<Object> options = options(entity, current);
        if (options.isEmpty()) return;
        Object picked = pick(options, current, value, entity.getRandom());
        if (picked != null && !picked.equals(current)) apply(holder, picked);
    }

    public static void setColor(Entity entity, String value) {
        if (entity instanceof Shulker) {
            setVariant(entity, value);
            return;
        }
        DyeColor current;
        if (entity instanceof Sheep sheep) current = sheep.getColor();
        else if (entity instanceof Wolf wolf) current = wolf.getCollarColor();
        else if (entity instanceof Cat cat) current = cat.getCollarColor();
        else return;
        List<Object> options = List.of((Object[]) COLORS);
        Object picked = pick(options, current, value, entity.getRandom());
        if (!(picked instanceof DyeColor color) || color == current) return;
        if (entity instanceof Sheep sheep) sheep.setColor(color);
        else if (entity instanceof Wolf wolf) ((WolfCollarInvoker) wolf).apoli$setCollarColor(color);
        else ((CatCollarInvoker) entity).apoli$setCollarColor(color);
    }

    @SuppressWarnings("unchecked")
    private static <T> void apply(VariantHolder<T> holder, Object value) {
        holder.setVariant((T) value);
    }

    private static List<Object> options(Entity entity, Object current) {
        List<Object> options = new ArrayList<>();
        if (current instanceof Enum<?> constant) {
            for (Object option : constant.getDeclaringClass().getEnumConstants()) {
                if (option != Rabbit.Variant.EVIL) options.add(option);
            }
        } else if (current instanceof VillagerType) {
            for (VillagerType type : BuiltInRegistries.VILLAGER_TYPE) options.add(type);
        } else if (current instanceof Holder<?> bound) {
            Optional<? extends ResourceKey<?>> key = bound.unwrapKey();
            if (key.isEmpty()) return options;
            Registry<?> registry = registry(entity, key.get());
            if (registry == null) return options;
            for (int id = 0; id < registry.size(); id++) {
                Optional<? extends Holder<?>> option = registry.getHolder(id);
                if (option.isPresent() && fits(entity, option.get())) options.add(option.get());
            }
        } else if (current instanceof Optional<?>) {
            options.add(Optional.empty());
            for (DyeColor color : COLORS) options.add(Optional.of(color));
        }
        return options;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static Registry<?> registry(Entity entity, ResourceKey<?> key) {
        ResourceKey<? extends Registry<Object>> registryKey = (ResourceKey<? extends Registry<Object>>) (Object) key.registryKey();
        Optional<? extends Registry<Object>> registry = entity.registryAccess().registry(registryKey);
        if (registry.isPresent()) return registry.get();
        return BuiltInRegistries.REGISTRY.get(registryKey.location());
    }

    private static boolean fits(Entity entity, Holder<?> option) {
        if (!(entity instanceof Painting painting)) return true;
        if (!(option.value() instanceof PaintingVariant variant)) return true;
        PaintingVariant current = painting.getVariant().value();
        return variant.width() == current.width() && variant.height() == current.height();
    }

    @Nullable
    private static Object pick(List<Object> options, Object current, String value, RandomSource random) {
        int size = options.size();
        int index = options.indexOf(current);
        switch (value) {
            case NEXT -> {
                return options.get(index < 0 ? 0 : (index + 1) % size);
            }
            case PREVIOUS -> {
                return options.get(index < 0 ? size - 1 : (index - 1 + size) % size);
            }
            case RANDOM -> {
                if (size == 1 || index < 0) return options.get(random.nextInt(size));
                int roll = random.nextInt(size - 1);
                return options.get(roll >= index ? roll + 1 : roll);
            }
            default -> {
                String wanted = value.toLowerCase(Locale.ROOT);
                ResourceLocation id = ResourceLocation.tryParse(wanted);
                for (int i = 0; i < size; i++) {
                    if (matches(options.get(i), wanted, id)) return options.get(i);
                }
                if (current instanceof Enum<?> constant) {
                    for (Object option : constant.getDeclaringClass().getEnumConstants()) {
                        if (matches(option, wanted, id)) return option;
                    }
                }
                return null;
            }
        }
    }

    private static boolean matches(Object option, String wanted, @Nullable ResourceLocation id) {
        String path = id != null && id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) ? id.getPath() : wanted;
        if (option instanceof Optional<?> color) {
            return color.isEmpty() ? path.equals("none") : matches(color.get(), wanted, id);
        }
        if (option instanceof StringRepresentable named) return named.getSerializedName().equals(path);
        if (option instanceof Enum<?> constant) return constant.name().toLowerCase(Locale.ROOT).equals(path);
        if (option instanceof VillagerType type) return id != null && id.equals(BuiltInRegistries.VILLAGER_TYPE.getKey(type));
        if (option instanceof Holder<?> holder) return id != null && holder.unwrapKey().map(key -> key.location().equals(id)).orElse(false);
        return false;
    }
}
