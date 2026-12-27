package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.compat.ModCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class Backpacks {
    public static final boolean PRESENT = ModCompat.SOPHISTICATED_BACKPACKS;

    private static final String FILL = "backpack_fill";
    private static final int FILL_INTERVAL = 10;

    private static volatile boolean fillRead;

    private Backpacks() {}

    public static void bootstrap() {
        if (PRESENT) SophisticatedAccess.register();
    }

    public static void noteVariable(String name) {
        if (!fillRead && name.endsWith(FILL)) fillRead = true;
    }

    public static boolean isBackpack(ItemStack stack) {
        return PRESENT && SophisticatedAccess.isBackpack(stack);
    }

    public static ItemStack worn(LivingEntity entity) {
        if (!PRESENT) return ItemStack.EMPTY;
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (SophisticatedAccess.isBackpack(chest)) return chest;
        return entity instanceof Player player ? SophisticatedAccess.find(player, true) : ItemStack.EMPTY;
    }

    public static boolean wears(LivingEntity entity, Predicate<ItemStack> wanted) {
        if (!PRESENT) return false;
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (SophisticatedAccess.isBackpack(chest) && wanted.test(chest)) return true;
        return entity instanceof Player player && SophisticatedAccess.any(player, true, wanted);
    }

    public static ItemStack first(LivingEntity entity) {
        ItemStack worn = worn(entity);
        if (!PRESENT || !worn.isEmpty() || !(entity instanceof Player player)) return worn;
        return SophisticatedAccess.find(player, false);
    }

    public static double fill(@Nullable Entity entity) {
        if (!PRESENT || !(entity instanceof LivingEntity living)) return 0;
        if (living.level().isClientSide()) return ClientBackpacks.fill(living.getId());
        return fill(first(living), living.level().getGameTime());
    }

    public static double fill(ItemStack stack, long now) {
        if (!isBackpack(stack) || !SophisticatedAccess.hasContents(stack)) return 0;
        TrackedInventory tracked = SophisticatedAccess.tracked(stack);
        if (tracked == null) return SophisticatedAccess.measureFill(stack);
        double known = tracked.apoli$knownFill(now);
        if (known >= 0) return known;
        double fill = SophisticatedAccess.measureFill(stack);
        tracked.apoli$rememberFill(fill, now);
        return fill;
    }

    public static @Nullable BackpackView view(LivingEntity entity, Optional<ResourceLocation> power, boolean edit) {
        if (!PRESENT || entity.level().isClientSide()) return null;
        ItemStack stack = power.isPresent() ? OwnBackpacks.stack(entity, power.get()) : first(entity);
        return contents(stack, edit);
    }

    public static @Nullable BackpackView contents(ItemStack stack, boolean edit) {
        if (!isBackpack(stack) || !edit && !SophisticatedAccess.hasContents(stack)) return null;
        return SophisticatedAccess.contents(stack, edit);
    }

    public static ItemStack stackAt(@Nullable Entity entity, int slot) {
        if (!(entity instanceof LivingEntity living)) return ItemStack.EMPTY;
        BackpackView backpack = view(living, Optional.empty(), false);
        return backpack == null ? ItemStack.EMPTY : backpack.getItem(slot);
    }

    public static boolean holds(ItemStack stack, Predicate<ItemStack> wanted) {
        BackpackView backpack = contents(stack, false);
        if (backpack == null) return false;
        for (int slot = 0; slot < backpack.getContainerSize(); slot++) {
            ItemStack held = backpack.getItem(slot);
            if (!held.isEmpty() && wanted.test(held)) return true;
        }
        return false;
    }

    public static boolean hasUpgrade(ItemStack stack, Predicate<ItemStack> wanted) {
        if (!isBackpack(stack)) return false;
        for (ItemStack upgrade : SophisticatedAccess.upgradeItems(stack)) {
            if (!upgrade.isEmpty() && wanted.test(upgrade)) return true;
        }
        return false;
    }

    public static int mainColor(ItemStack stack) {
        return SophisticatedAccess.mainColor(stack);
    }

    public static int accentColor(ItemStack stack) {
        return SophisticatedAccess.accentColor(stack);
    }

    public static void openFirst(ServerPlayer player) {
        if (PRESENT) SophisticatedAccess.openFirst(player);
    }

    static Set<String> names(Player player, boolean worn) {
        return player.level().isClientSide() ? ClientBackpacks.names(player, worn) : OwnBackpacks.names(player, worn);
    }

    static ItemStack own(Player player, String name) {
        return player.level().isClientSide() ? ClientBackpacks.stack(player, name) : OwnBackpacks.stack(player, name);
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        UpgradeLocks.tick(server, now);
        if (fillRead && now % FILL_INTERVAL == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) OwnBackpacks.noteFill(player, (float) fill(player));
        }
        OwnBackpacks.sendChanges(server);
    }

    public static void onStartTracking(Entity tracked, ServerPlayer viewer) {
        if (tracked instanceof ServerPlayer player) OwnBackpacks.showTo(player, viewer);
    }

    public static void onPlayerLeave(ServerPlayer player) {
        UUID id = player.getUUID();
        OwnBackpacks.onPlayerLeave(player);
        BackpackMenus.forget(id);
        BackpackInserts.forget(id);
    }

    public static void onServerStopped() {
        OwnBackpacks.clear();
        BackpackMenus.clear();
        BackpackInserts.clear();
        UpgradeLocks.clear();
    }
}
