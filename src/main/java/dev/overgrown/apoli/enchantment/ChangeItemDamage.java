package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;

public record ChangeItemDamage(LevelBasedValue amount) implements EnchantmentEntityEffect {
    public static final MapCodec<ChangeItemDamage> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LevelBasedValue.CODEC.fieldOf("amount").forGetter(ChangeItemDamage::amount)
    ).apply(i, ChangeItemDamage::new));

    @Override
    public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
        ItemStack stack = item.itemStack();
        if (!stack.has(DataComponents.MAX_DAMAGE) || !stack.has(DataComponents.DAMAGE)) return;
        ServerPlayer player = item.owner() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        stack.hurtAndBreak((int) amount.calculate(enchantmentLevel), level, player, item.onBreak());
    }

    @Override
    public MapCodec<ChangeItemDamage> codec() {
        return CODEC;
    }
}
