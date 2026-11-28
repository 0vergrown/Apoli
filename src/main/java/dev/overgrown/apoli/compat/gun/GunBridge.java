package dev.overgrown.apoli.compat.gun;

import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.pointblank.PointBlankGuns;
import dev.overgrown.apoli.compat.pointblank.PointBlankReloads;
import dev.overgrown.apoli.compat.tacz.TaczGuns;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class GunBridge {
    private GunBridge() {}

    public static @Nullable ResourceLocation gunId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (ModCompat.POINT_BLANK) {
            ResourceLocation id = PointBlankGuns.gunId(stack);
            if (id != null) return id;
        }
        if (ModCompat.TACZ) return TaczGuns.gunId(stack);
        return null;
    }

    // The gun's type in its own mod, such as "pistol", or null when it has none.
    public static @Nullable String gunType(ResourceLocation gun) {
        if (ModCompat.POINT_BLANK) {
            String type = PointBlankGuns.gunType(gun);
            if (type != null) return type;
        }
        return ModCompat.TACZ ? TaczGuns.gunType(gun) : null;
    }

    public static boolean isAiming(LivingEntity entity) {
        if (ModCompat.POINT_BLANK && PointBlankGuns.isAiming(entity)) return true;
        return ModCompat.TACZ && TaczGuns.isAiming(entity);
    }

    public static boolean isReloading(LivingEntity entity) {
        if (ModCompat.POINT_BLANK && PointBlankReloads.isReloading(entity)) return true;
        return ModCompat.TACZ && TaczGuns.isReloading(entity);
    }

    // "auto", "semi" or "burst".
    public static @Nullable String fireMode(ItemStack stack) {
        if (ModCompat.POINT_BLANK && PointBlankGuns.isGun(stack)) return PointBlankGuns.fireMode(stack);
        return ModCompat.TACZ ? TaczGuns.fireMode(stack) : null;
    }

    // Rounds in the magazine.
    public static int rounds(ItemStack stack) {
        if (ModCompat.POINT_BLANK && PointBlankGuns.isGun(stack)) return PointBlankGuns.rounds(stack);
        return ModCompat.TACZ ? TaczGuns.rounds(stack) : 0;
    }

    public static boolean hasAttachment(ItemStack stack, ResourceLocation attachment) {
        if (ModCompat.POINT_BLANK && PointBlankGuns.isGun(stack)) return PointBlankGuns.hasAttachment(stack, attachment);
        return ModCompat.TACZ ? TaczGuns.hasAttachment(stack, attachment) : false;
    }

    public static boolean hasAttachmentType(ItemStack stack, String type) {
        if (ModCompat.POINT_BLANK && PointBlankGuns.isGun(stack)) return PointBlankGuns.hasAttachmentType(stack, type);
        return ModCompat.TACZ ? TaczGuns.hasAttachmentType(stack, type) : false;
    }

    public static @Nullable ResourceLocation ammoId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (ModCompat.POINT_BLANK) {
            ResourceLocation id = PointBlankGuns.ammoId(stack);
            if (id != null) return id;
        }
        return ModCompat.TACZ ? TaczGuns.ammoId(stack) : null;
    }

    // Adds rounds to the magazine, up to its size. The holder is the entity carrying the gun, when known.
    public static void refill(ItemStack stack, int rounds, @Nullable LivingEntity holder) {
        if (stack.isEmpty()) return;
        if (ModCompat.POINT_BLANK && PointBlankGuns.isGun(stack)) PointBlankGuns.refill(stack, rounds, holder);
        else if (ModCompat.TACZ) TaczGuns.refill(stack, rounds);
    }
}
