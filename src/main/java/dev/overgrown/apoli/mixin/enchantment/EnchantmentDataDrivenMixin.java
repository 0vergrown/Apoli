package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.DataEnchantment;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import dev.overgrown.apoli.enchantment.EnchantmentDataAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Enchantment.class, priority = 100)
public abstract class EnchantmentDataDrivenMixin {
    @Unique
    private EnchantmentData apoli$attached() {
        return ((EnchantmentDataAccess) this).apoli$data();
    }

    @ModifyReturnValue(method = "getRarity", at = @At("RETURN"))
    private Enchantment.Rarity apoli$rarity(Enchantment.Rarity original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : DataEnchantment.rarityFor(data.definition().weight());
    }

    @ModifyReturnValue(method = "getMaxLevel", at = @At("RETURN"))
    private int apoli$maxLevel(int original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.definition().maxLevel();
    }

    @ModifyReturnValue(method = "getMinCost", at = @At("RETURN"))
    private int apoli$minCost(int original, int level) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.definition().minCost().calculate(level);
    }

    @ModifyReturnValue(method = "getMaxCost", at = @At("RETURN"))
    private int apoli$maxCost(int original, int level) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.definition().maxCost().calculate(level);
    }

    @ModifyReturnValue(method = "checkCompatibility", at = @At("RETURN"))
    private boolean apoli$compatibility(boolean original, Enchantment other) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : (Object) this != other && !data.excludes(other);
    }

    @ModifyReturnValue(method = "getDescriptionId", at = @At("RETURN"))
    private String apoli$descriptionId(String original) {
        EnchantmentData data = apoli$attached();
        return data != null && data.description().getContents() instanceof TranslatableContents translatable
            ? translatable.getKey() : original;
    }

    @ModifyReturnValue(method = "getFullname", at = @At("RETURN"))
    private Component apoli$fullname(Component original, int level) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.fullname(level);
    }

    @ModifyReturnValue(method = "canEnchant", at = @At("RETURN"))
    private boolean apoli$canEnchant(boolean original, ItemStack stack) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.definition().isSupportedItem(stack);
    }

    @ModifyReturnValue(method = "isTreasureOnly", at = @At("RETURN"))
    private boolean apoli$treasure(boolean original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.is(ApoliEnchantments.TREASURE);
    }

    @ModifyReturnValue(method = "isCurse", at = @At("RETURN"))
    private boolean apoli$curse(boolean original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.isCurse();
    }

    @ModifyReturnValue(method = "isTradeable", at = @At("RETURN"))
    private boolean apoli$tradeable(boolean original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.is(ApoliEnchantments.TRADEABLE);
    }

    @ModifyReturnValue(method = "isDiscoverable", at = @At("RETURN"))
    private boolean apoli$discoverable(boolean original) {
        EnchantmentData data = apoli$attached();
        return data == null ? original : data.is(ApoliEnchantments.ON_RANDOM_LOOT);
    }
}
