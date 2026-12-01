package dev.overgrown.apoli.compat.tacz;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class TaczGuns {
    private TaczGuns() {}

    public static @Nullable ResourceLocation gunId(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? null : gun.getGunId(stack);
    }

    // The type in the gun pack's index file, such as "sniper".
    public static @Nullable String gunType(ResourceLocation gun) {
        return TimelessAPI.getCommonGunIndex(gun).map(index -> index.getType()).orElse(null);
    }

    public static boolean isAiming(LivingEntity entity) {
        return IGun.getIGunOrNull(entity.getMainHandItem()) != null && IGunOperator.fromLivingEntity(entity).getSynIsAiming();
    }

    public static boolean isReloading(LivingEntity entity) {
        return IGun.getIGunOrNull(entity.getMainHandItem()) != null
            && IGunOperator.fromLivingEntity(entity).getSynReloadState().getStateType().isReloading();
    }

    public static @Nullable String fireMode(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? null : gun.getFireMode(stack).name().toLowerCase(Locale.ROOT);
    }

    public static int rounds(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : gun.getCurrentAmmoCount(stack);
    }

    public static boolean hasAttachment(ItemStack stack, ResourceLocation attachment) {
        for (AttachmentType type : AttachmentType.values()) {
            if (type != AttachmentType.NONE && attachment.equals(attachment(stack, type))) return true;
        }
        return false;
    }

    public static boolean hasAttachmentType(ItemStack stack, String name) {
        for (AttachmentType type : AttachmentType.values()) {
            if (type != AttachmentType.NONE && type.name().equalsIgnoreCase(name)) return attachment(stack, type) != null;
        }
        return false;
    }

    private static @Nullable ResourceLocation attachment(ItemStack stack, AttachmentType type) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return null;
        ResourceLocation id = gun.getAttachmentId(stack, type);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) id = gun.getBuiltInAttachmentId(stack, type);
        return id == null || DefaultAssets.isEmptyAttachmentId(id) ? null : id;
    }

    public static @Nullable ResourceLocation ammoId(ItemStack stack) {
        IAmmo ammo = IAmmo.getIAmmoOrNull(stack);
        return ammo == null ? null : ammo.getAmmoId(stack);
    }

    public static void refill(ItemStack stack, int rounds) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return;
        int max = TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
            .map(index -> AttachmentDataUtils.getAmmoCountWithAttachment(stack, index.getGunData())).orElse(0);
        int now = gun.getCurrentAmmoCount(stack);
        int added = Math.min(rounds, max - now);
        if (added > 0) gun.setCurrentAmmoCount(stack, now + added);
    }
}
