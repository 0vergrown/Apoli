package dev.overgrown.apoli.compat.pointblank;

import com.vicmatskiv.pointblank.attachment.Attachment;
import com.vicmatskiv.pointblank.attachment.Attachments;
import com.vicmatskiv.pointblank.item.AmmoItem;
import com.vicmatskiv.pointblank.item.FireMode;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import dev.overgrown.apoli.network.payload.GunAmmoS2C;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

public final class PointBlankGuns {
    private PointBlankGuns() {}

    public static boolean isGun(ItemStack stack) {
        return stack.getItem() instanceof GunItem;
    }

    public static @Nullable ResourceLocation gunId(ItemStack stack) {
        return stack.getItem() instanceof GunItem ? BuiltInRegistries.ITEM.getKey(stack.getItem()) : null;
    }

    public static ResourceLocation hurtingGun(Item self, @Nullable ItemStack gunStack) {
        Item item = gunStack != null && !gunStack.isEmpty() ? gunStack.getItem() : self;
        return BuiltInRegistries.ITEM.getKey(item);
    }

    // Point Blank has no gun types, only how a gun is held: "rifle" or "pistol".
    public static @Nullable String gunType(ResourceLocation gun) {
        return BuiltInRegistries.ITEM.get(gun) instanceof GunItem item && item.getAnimationType() != null
            ? item.getAnimationType().name().toLowerCase(Locale.ROOT) : null;
    }

    public static boolean isAiming(LivingEntity entity) {
        ItemStack held = entity.getMainHandItem();
        return held.getItem() instanceof GunItem && GunItem.isAiming(held);
    }

    public static @Nullable String fireMode(ItemStack stack) {
        FireMode mode = GunItem.getSelectedFireModeType(stack);
        if (mode == null) return null;
        return switch (mode) {
            case SINGLE -> "semi";
            case AUTOMATIC -> "auto";
            case BURST -> "burst";
        };
    }

    public static int rounds(ItemStack stack) {
        FireModeInstance mode = GunItem.getFireModeInstance(stack);
        return mode == null ? 0 : GunItem.getAmmo(stack, mode);
    }

    public static boolean hasAttachment(ItemStack stack, ResourceLocation attachment) {
        for (ItemStack part : Attachments.getAttachments(stack, true).values()) {
            if (BuiltInRegistries.ITEM.getKey(part.getItem()).equals(attachment)) return true;
        }
        return false;
    }

    public static boolean hasAttachmentType(ItemStack stack, String type) {
        for (ItemStack part : Attachments.getAttachments(stack, true).values()) {
            if (part.getItem() instanceof Attachment attachment && attachment.getCategory().getName().equals(type)) return true;
        }
        return false;
    }

    public static @Nullable ResourceLocation ammoId(ItemStack stack) {
        return stack.getItem() instanceof AmmoItem ? BuiltInRegistries.ITEM.getKey(stack.getItem()) : null;
    }

    public static void refill(ItemStack stack, int rounds, @Nullable LivingEntity holder) {
        FireModeInstance mode = GunItem.getFireModeInstance(stack);
        if (!(stack.getItem() instanceof GunItem gun) || mode == null) return;
        int max = gun.getMaxAmmoCapacity(stack, mode);
        if (max == GunItem.INFINITE_AMMO) return;
        int now = GunItem.getAmmo(stack, mode);
        int added = Math.min(rounds, max - now);
        if (added <= 0) return;
        GunItem.setAmmo(stack, mode, now + added);
        roundsAdded(holder, stack, added);
    }

    // Tells the client of a player holding the gun that it has more rounds than it thinks.
    public static void roundsAdded(@Nullable LivingEntity holder, ItemStack stack, int added) {
        if (!(holder instanceof ServerPlayer player)) return;
        UUID id = GunItem.getItemStackId(stack);
        if (id != null && id.equals(GunItem.getItemStackId(player.getMainHandItem()))) GunAmmoS2C.send(player, id, added);
    }
}
