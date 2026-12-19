package dev.overgrown.apoli.enchantment.effects;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class EnchantmentExplosionCalculator extends ExplosionDamageCalculator {
    private final boolean explodesBlocks;
    private final boolean damagesEntities;
    @Nullable
    private final Float knockbackMultiplier;
    @Nullable
    private final HolderSet<Block> immuneBlocks;

    public EnchantmentExplosionCalculator(boolean explodesBlocks, boolean damagesEntities, @Nullable Float knockbackMultiplier, @Nullable HolderSet<Block> immuneBlocks) {
        this.explodesBlocks = explodesBlocks;
        this.damagesEntities = damagesEntities;
        this.knockbackMultiplier = knockbackMultiplier;
        this.immuneBlocks = immuneBlocks;
    }

    @Override
    public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
        if (immuneBlocks != null) return state.is(immuneBlocks) ? Optional.of(3600000.0F) : Optional.empty();
        return super.getBlockExplosionResistance(explosion, level, pos, state, fluid);
    }

    @Override
    public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
        return explodesBlocks;
    }

    public boolean damagesEntities() {
        return damagesEntities;
    }

    public double knockbackMultiplier() {
        return knockbackMultiplier == null ? 1.0 : knockbackMultiplier;
    }
}
