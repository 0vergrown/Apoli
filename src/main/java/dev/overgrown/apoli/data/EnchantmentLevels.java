package dev.overgrown.apoli.data;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class EnchantmentLevels {

    private final ResourceLocation id;
    private volatile Enchantment enchantment;

    private EnchantmentLevels(ResourceLocation id) {
        this.id = id;
    }

    public static EnchantmentLevels of(ResourceLocation id) {
        return new EnchantmentLevels(id);
    }

    public ResourceLocation id() {
        return id;
    }

    public int levelIn(@Nullable Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) return 0;
        Enchantment resolved = resolve();
        return resolved == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(resolved, stack);
    }

    public @Nullable Enchantment resolve() {
        Enchantment resolved = enchantment;
        if (resolved == null) {
            resolved = BuiltInRegistries.ENCHANTMENT.get(id);
            enchantment = resolved;
        }
        return resolved;
    }

    public static void write(ItemStack stack, Map<Enchantment, Integer> levels) {
        if (stack.is(Items.ENCHANTED_BOOK)) stack.removeTagKey("StoredEnchantments");
        EnchantmentHelper.setEnchantments(levels, stack);
    }
}
