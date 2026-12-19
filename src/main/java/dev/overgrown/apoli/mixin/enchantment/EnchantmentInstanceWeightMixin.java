package dev.overgrown.apoli.mixin.enchantment;

import dev.overgrown.apoli.enchantment.EnchantmentData;
import net.minecraft.util.random.Weight;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(EnchantmentInstance.class)
public abstract class EnchantmentInstanceWeightMixin extends WeightedEntry.IntrusiveBase {
    @Shadow
    @Final
    public Enchantment enchantment;

    private EnchantmentInstanceWeightMixin(int weight) {
        super(weight);
    }

    @Override
    public Weight getWeight() {
        EnchantmentData data = EnchantmentData.of(this.enchantment);
        return data != null ? Weight.of(data.definition().weight()) : super.getWeight();
    }
}
