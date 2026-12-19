package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SpawnerBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SpawnerBlock.class)
public abstract class SpawnerExperienceEnchantmentMixin {
    @ModifyArg(method = "spawnAfterBreak", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/SpawnerBlock;popExperience(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)V"), index = 2)
    private int apoli$blockExperience(int experience, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEngine.active() ? EnchantmentEngine.processBlockExperience(level, stack, experience) : experience;
    }
}
