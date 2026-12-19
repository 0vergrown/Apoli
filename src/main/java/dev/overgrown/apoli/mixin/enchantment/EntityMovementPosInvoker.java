package dev.overgrown.apoli.mixin.enchantment;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityMovementPosInvoker {
    @Invoker("getBlockPosBelowThatAffectsMyMovement")
    BlockPos apoli$getBlockPosBelowThatAffectsMyMovement();
}
