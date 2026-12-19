package dev.overgrown.apoli.enchantment.effects;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantedItemInUse;
import dev.overgrown.apoli.enchantment.LevelBasedValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

public final class EnchantmentAttributeEffect implements EnchantmentLocationBasedEffect {
    public static final Codec<Attribute> ATTRIBUTE = ResourceLocation.CODEC.comapFlatMap(id -> {
        Attribute attribute = ApoliAttributes.get(id);
        return attribute == null ? DataResult.error(() -> "Unknown attribute: " + id) : DataResult.success(attribute);
    }, attribute -> BuiltInRegistries.ATTRIBUTE.getKey(attribute));

    public static final Codec<AttributeModifier.Operation> OPERATION = Codec.STRING.comapFlatMap(name -> switch (name) {
        case "add_value", "addition" -> DataResult.success(AttributeModifier.Operation.ADDITION);
        case "add_multiplied_base", "multiply_base" -> DataResult.success(AttributeModifier.Operation.MULTIPLY_BASE);
        case "add_multiplied_total", "multiply_total" -> DataResult.success(AttributeModifier.Operation.MULTIPLY_TOTAL);
        default -> DataResult.error(() -> "Unknown attribute modifier operation: " + name);
    }, operation -> switch (operation) {
        case ADDITION -> "add_value";
        case MULTIPLY_BASE -> "add_multiplied_base";
        case MULTIPLY_TOTAL -> "add_multiplied_total";
    });

    public static final MapCodec<EnchantmentAttributeEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ResourceLocation.CODEC.fieldOf("id").forGetter(EnchantmentAttributeEffect::id),
        ATTRIBUTE.fieldOf("attribute").forGetter(EnchantmentAttributeEffect::attribute),
        LevelBasedValue.CODEC.fieldOf("amount").forGetter(EnchantmentAttributeEffect::amount),
        OPERATION.fieldOf("operation").forGetter(EnchantmentAttributeEffect::operation)
    ).apply(i, EnchantmentAttributeEffect::new));

    private final ResourceLocation id;
    private final Attribute attribute;
    private final LevelBasedValue amount;
    private final AttributeModifier.Operation operation;
    private final String[] names = new String[EquipmentSlot.values().length];
    private final UUID[] uuids = new UUID[EquipmentSlot.values().length];

    public EnchantmentAttributeEffect(ResourceLocation id, Attribute attribute, LevelBasedValue amount, AttributeModifier.Operation operation) {
        this.id = id;
        this.attribute = attribute;
        this.amount = amount;
        this.operation = operation;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            String name = id + "/" + slot.getName().toLowerCase(Locale.ROOT);
            names[slot.ordinal()] = name;
            uuids[slot.ordinal()] = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        }
    }

    public ResourceLocation id() {
        return id;
    }

    public Attribute attribute() {
        return attribute;
    }

    public LevelBasedValue amount() {
        return amount;
    }

    public AttributeModifier.Operation operation() {
        return operation;
    }

    public AttributeModifier modifier(int level, EquipmentSlot slot) {
        return new AttributeModifier(uuids[slot.ordinal()], names[slot.ordinal()], amount.calculate(level), operation);
    }

    @Override
    public void onChangedBlock(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position, boolean becameActive) {
        if (becameActive && entity instanceof LivingEntity living && item.inSlot() != null) {
            living.getAttributes().addTransientAttributeModifiers(map(enchantmentLevel, item.inSlot()));
        }
    }

    @Override
    public void onDeactivated(EnchantedItemInUse item, Entity entity, Vec3 position, int enchantmentLevel) {
        if (entity instanceof LivingEntity living && item.inSlot() != null) {
            living.getAttributes().removeAttributeModifiers(map(enchantmentLevel, item.inSlot()));
        }
    }

    private Multimap<Attribute, AttributeModifier> map(int level, EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> map = HashMultimap.create();
        map.put(attribute, modifier(level, slot));
        return map;
    }

    @Override
    public MapCodec<EnchantmentAttributeEffect> codec() {
        return CODEC;
    }
}
