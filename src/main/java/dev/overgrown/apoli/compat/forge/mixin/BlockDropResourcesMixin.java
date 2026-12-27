package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Block.class)
public abstract class BlockDropResourcesMixin {
    @WrapMethod(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;"
        + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/item/ItemStack;Z)V", remap = false)
    private static void apoli$scopeDropResources(BlockState state, Level level, BlockPos pos, @Nullable BlockEntity blockEntity,
                                                 @Nullable Entity entity, ItemStack tool, boolean dropExperience, Operation<Void> original) {
        boolean scoped = ModifyEnchantmentLevelHandler.beginToolScope(entity, tool);
        try {
            original.call(state, level, pos, blockEntity, entity, tool, dropExperience);
        } finally {
            if (scoped) ModifyEnchantmentLevelHandler.endToolScope();
        }
    }
}
