package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;

public enum EquipmentSlotGroup implements StringRepresentable {
    ANY("any"),
    MAINHAND("mainhand"),
    OFFHAND("offhand"),
    HAND("hand"),
    FEET("feet"),
    LEGS("legs"),
    CHEST("chest"),
    HEAD("head"),
    ARMOR("armor"),
    BODY("body");

    public static final Codec<EquipmentSlotGroup> CODEC = StringRepresentable.fromEnum(EquipmentSlotGroup::values);

    private final String id;

    EquipmentSlotGroup(String id) {
        this.id = id;
    }

    public boolean test(EquipmentSlot slot) {
        return switch (this) {
            case ANY -> true;
            case MAINHAND -> slot == EquipmentSlot.MAINHAND;
            case OFFHAND -> slot == EquipmentSlot.OFFHAND;
            case HAND -> slot.getType() == EquipmentSlot.Type.HAND;
            case FEET -> slot == EquipmentSlot.FEET;
            case LEGS -> slot == EquipmentSlot.LEGS;
            case CHEST -> slot == EquipmentSlot.CHEST;
            case HEAD -> slot == EquipmentSlot.HEAD;
            case ARMOR -> slot.getType() == EquipmentSlot.Type.ARMOR;
            case BODY -> false;
        };
    }

    public static EquipmentSlotGroup bySlot(EquipmentSlot slot) {
        return switch (slot) {
            case MAINHAND -> MAINHAND;
            case OFFHAND -> OFFHAND;
            case FEET -> FEET;
            case LEGS -> LEGS;
            case CHEST -> CHEST;
            case HEAD -> HEAD;
        };
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
