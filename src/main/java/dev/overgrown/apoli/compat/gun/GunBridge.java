package dev.overgrown.apoli.compat.gun;

import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.pointblank.PointBlankGuns;
import dev.overgrown.apoli.compat.pointblank.PointBlankReloads;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class GunBridge {
    private GunBridge() {}

    public static @Nullable ResourceLocation gunId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (ModCompat.POINT_BLANK) return PointBlankGuns.gunId(stack);
        return null;
    }

    // The gun's type in its own mod, such as "pistol", or null when it has none.
    public static @Nullable String gunType(ResourceLocation gun) {
        return ModCompat.POINT_BLANK ? PointBlankGuns.gunType(gun) : null;
    }

    public static boolean isAiming(LivingEntity entity) {
        return ModCompat.POINT_BLANK && PointBlankGuns.isAiming(entity);
    }

    public static boolean isReloading(LivingEntity entity) {
        return ModCompat.POINT_BLANK && PointBlankReloads.isReloading(entity);
    }

    // "auto", "semi" or "burst".
    public static @Nullable String fireMode(ItemStack stack) {
        return ModCompat.POINT_BLANK ? PointBlankGuns.fireMode(stack) : null;
    }

    // Rounds in the magazine.
    public static int rounds(ItemStack stack) {
        return ModCompat.POINT_BLANK ? PointBlankGuns.rounds(stack) : 0;
    }

    public static boolean hasAttachment(ItemStack stack, ResourceLocation attachment) {
        return ModCompat.POINT_BLANK ? PointBlankGuns.hasAttachment(stack, attachment) : false;
    }

    public static boolean hasAttachmentType(ItemStack stack, String type) {
        return ModCompat.POINT_BLANK ? PointBlankGuns.hasAttachmentType(stack, type) : false;
    }

    public static @Nullable ResourceLocation ammoId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        return ModCompat.POINT_BLANK ? PointBlankGuns.ammoId(stack) : null;
    }

    // Adds rounds to the magazine, up to its size. The holder is the entity carrying the gun, when known.
    public static void refill(ItemStack stack, int rounds, @Nullable LivingEntity holder) {
        if (stack.isEmpty()) return;
        if (ModCompat.POINT_BLANK) PointBlankGuns.refill(stack, rounds, holder);
    }
}
