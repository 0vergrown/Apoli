package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.enchantment.effects.EnchantmentEntityEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentLocationBasedEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentValueEffect;
import dev.overgrown.apoli.enchantment.loot.ModernLootConditions;
import dev.overgrown.apoli.enchantment.loot.UnobstructedPredicate;
import dev.overgrown.apoli.enchantment.providers.EnchantmentProvider;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

public final class ApoliEnchantments {
    public static final TagKey<Enchantment> IN_ENCHANTING_TABLE = EnchantmentData.tag("in_enchanting_table");
    public static final TagKey<Enchantment> TREASURE = EnchantmentData.tag("treasure");
    public static final TagKey<Enchantment> ON_RANDOM_LOOT = EnchantmentData.tag("on_random_loot");
    public static final TagKey<Enchantment> TRADEABLE = EnchantmentData.tag("tradeable");
    public static final TagKey<Enchantment> DOUBLE_TRADE_PRICE = EnchantmentData.tag("double_trade_price");
    public static final TagKey<Enchantment> ON_TRADED_EQUIPMENT = EnchantmentData.tag("on_traded_equipment");
    public static final TagKey<Enchantment> PREVENTS_BEE_SPAWNS_WHEN_MINING = EnchantmentData.tag("prevents_bee_spawns_when_mining");
    public static final TagKey<Enchantment> PREVENTS_DECORATED_POT_SHATTERING = EnchantmentData.tag("prevents_decorated_pot_shattering");
    public static final TagKey<Enchantment> PREVENTS_ICE_MELTING = EnchantmentData.tag("prevents_ice_melting");
    public static final TagKey<Enchantment> PREVENTS_INFESTED_SPAWNS = EnchantmentData.tag("prevents_infested_spawns");

    private static final ThreadLocal<TagKey<Enchantment>> SELECTION = new ThreadLocal<>();

    private ApoliEnchantments() {}

    public static void init() {
        LevelBasedValue.bootstrap();
        EnchantmentValueEffect.bootstrap();
        EnchantmentEntityEffect.bootstrap();
        EnchantmentLocationBasedEffect.bootstrap();
        EnchantmentProvider.bootstrap();
        ModernLootConditions.register();
        UnobstructedPredicate.register();
    }

    @Nullable
    public static TagKey<Enchantment> selection() {
        return SELECTION.get();
    }

    @Nullable
    public static TagKey<Enchantment> beginSelection(TagKey<Enchantment> tag) {
        TagKey<Enchantment> previous = SELECTION.get();
        SELECTION.set(tag);
        return previous;
    }

    public static void endSelection(@Nullable TagKey<Enchantment> previous) {
        if (previous == null) {
            SELECTION.remove();
        } else {
            SELECTION.set(previous);
        }
    }
}
