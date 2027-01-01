package dev.overgrown.apoli.data;

public final class BodyAttachments {
    private BodyAttachments() {}

    public static final int RIGHT_WING = 1;
    public static final int LEFT_WING = 1 << 1;
    public static final int WING_PAIR = 1 << 2;
    public static final int RIGHT_EAR = 1 << 3;
    public static final int LEFT_EAR = 1 << 4;
    public static final int EAR_PAIR = 1 << 5;
    public static final int HORNS = 1 << 6;
    public static final int SNOUT = 1 << 7;
    public static final int TAIL = 1 << 8;
    public static final int RIGHT_ARM_CLAW = 1 << 9;
    public static final int LEFT_ARM_CLAW = 1 << 10;
    public static final int RIGHT_LEG_CLAW = 1 << 11;
    public static final int LEFT_LEG_CLAW = 1 << 12;
    public static final int CHEST = 1 << 13;
    public static final int CAPE = 1 << 14;
    public static final int RIGHT_DIGITIGRADE_LEG = 1 << 15;
    public static final int LEFT_DIGITIGRADE_LEG = 1 << 16;
    public static final int HALO = 1 << 17;
    public static final int RIGHT_ITEM = 1 << 18;
    public static final int LEFT_ITEM = 1 << 19;
    public static final int ARMOR_HEAD = 1 << 20;
    public static final int ARMOR_CHEST = 1 << 21;
    public static final int ARMOR_LEGS = 1 << 22;
    public static final int ARMOR_FEET = 1 << 23;
    public static final int CLOAK = 1 << 24;
    public static final int ELYTRA = 1 << 25;
    public static final int HEAD_ITEM = 1 << 26;
    public static final int COUNT = 27;

    public static final int WINGS = RIGHT_WING | LEFT_WING | WING_PAIR;
    public static final int EARS = RIGHT_EAR | LEFT_EAR | EAR_PAIR;
    public static final int CLAWS = RIGHT_ARM_CLAW | LEFT_ARM_CLAW | RIGHT_LEG_CLAW | LEFT_LEG_CLAW;
    public static final int DIGITIGRADE_LEGS = RIGHT_DIGITIGRADE_LEG | LEFT_DIGITIGRADE_LEG;
    public static final int ITEMS = RIGHT_ITEM | LEFT_ITEM;
    public static final int ARMOR = ARMOR_HEAD | ARMOR_CHEST | ARMOR_LEGS | ARMOR_FEET;
    public static final int LAYERS = ITEMS | ARMOR | CLOAK | ELYTRA | HEAD_ITEM;

    public static int index(int bit) {
        return Integer.numberOfTrailingZeros(bit);
    }
}
