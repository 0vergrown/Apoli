package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.enchantment.effects.EnchantmentLocationBasedEffect;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Map;
import java.util.Set;

public interface LocationEffectsAccess {
    Map<Enchantment, Set<EnchantmentLocationBasedEffect>> apoli$activeLocationDependentEnchantments();
}
