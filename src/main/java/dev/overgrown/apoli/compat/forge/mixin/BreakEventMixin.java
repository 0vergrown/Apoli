package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraftforge.event.level.BlockEvent$BreakEvent", remap = false)
public abstract class BreakEventMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;getExpDrop(Lnet/minecraft/world/level/LevelReader;"
            + "Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;II)I", remap = false), remap = false)
    private int apoli$blockExperience(BlockState state, LevelReader level, RandomSource random, BlockPos pos, int fortune, int silkTouch,
                                      Operation<Integer> original, @Local(argsOnly = true) Player player) {
        int silk = EnchantmentEngine.drives(Enchantments.SILK_TOUCH) ? 0 : silkTouch;
        int experience = original.call(state, level, random, pos, fortune, silk);
        if (!EnchantmentEngine.active() || !(level instanceof ServerLevel serverLevel)) return experience;
        if (experience <= 0 && (silk > 0 || !(state.getBlock() instanceof DropExperienceBlock))) return experience;
        return EnchantmentEngine.processBlockExperience(serverLevel, player.getMainHandItem(), experience);
    }
}
