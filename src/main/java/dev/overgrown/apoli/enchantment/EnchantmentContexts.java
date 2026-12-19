package dev.overgrown.apoli.enchantment;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class EnchantmentContexts {
    private EnchantmentContexts() {}

    public static final LootContextParam<Integer> ENCHANTMENT_LEVEL = new LootContextParam<>(new ResourceLocation("enchantment_level"));
    public static final LootContextParam<Boolean> ENCHANTMENT_ACTIVE = new LootContextParam<>(new ResourceLocation("enchantment_active"));

    public static final LootContextParamSet ENCHANTED_DAMAGE = LootContextParamSet.builder()
        .required(LootContextParams.THIS_ENTITY)
        .required(ENCHANTMENT_LEVEL)
        .required(LootContextParams.ORIGIN)
        .required(LootContextParams.DAMAGE_SOURCE)
        .optional(LootContextParams.DIRECT_KILLER_ENTITY)
        .optional(LootContextParams.KILLER_ENTITY)
        .build();

    public static final LootContextParamSet ENCHANTED_ITEM = LootContextParamSet.builder()
        .required(LootContextParams.TOOL)
        .required(ENCHANTMENT_LEVEL)
        .build();

    public static final LootContextParamSet ENCHANTED_LOCATION = LootContextParamSet.builder()
        .required(LootContextParams.THIS_ENTITY)
        .required(ENCHANTMENT_LEVEL)
        .required(LootContextParams.ORIGIN)
        .required(ENCHANTMENT_ACTIVE)
        .build();

    public static final LootContextParamSet ENCHANTED_ENTITY = LootContextParamSet.builder()
        .required(LootContextParams.THIS_ENTITY)
        .required(ENCHANTMENT_LEVEL)
        .required(LootContextParams.ORIGIN)
        .build();

    public static final LootContextParamSet HIT_BLOCK = LootContextParamSet.builder()
        .required(LootContextParams.THIS_ENTITY)
        .required(ENCHANTMENT_LEVEL)
        .required(LootContextParams.ORIGIN)
        .required(LootContextParams.BLOCK_STATE)
        .build();

    public static LootContext damage(ServerLevel level, int enchantmentLevel, Entity entity, DamageSource source) {
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, entity)
            .withParameter(ENCHANTMENT_LEVEL, enchantmentLevel)
            .withParameter(LootContextParams.ORIGIN, entity.position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, source)
            .withOptionalParameter(LootContextParams.KILLER_ENTITY, source.getEntity())
            .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, source.getDirectEntity())
            .create(ENCHANTED_DAMAGE);
        return new LootContext.Builder(params).create(null);
    }

    public static LootContext item(ServerLevel level, int enchantmentLevel, ItemStack stack) {
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.TOOL, stack)
            .withParameter(ENCHANTMENT_LEVEL, enchantmentLevel)
            .create(ENCHANTED_ITEM);
        return new LootContext.Builder(params).create(null);
    }

    public static LootContext location(ServerLevel level, int enchantmentLevel, Entity entity, boolean active) {
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, entity)
            .withParameter(ENCHANTMENT_LEVEL, enchantmentLevel)
            .withParameter(LootContextParams.ORIGIN, entity.position())
            .withParameter(ENCHANTMENT_ACTIVE, active)
            .create(ENCHANTED_LOCATION);
        return new LootContext.Builder(params).create(null);
    }

    public static LootContext entity(ServerLevel level, int enchantmentLevel, Entity entity, Vec3 origin) {
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, entity)
            .withParameter(ENCHANTMENT_LEVEL, enchantmentLevel)
            .withParameter(LootContextParams.ORIGIN, origin)
            .create(ENCHANTED_ENTITY);
        return new LootContext.Builder(params).create(null);
    }

    public static LootContext blockHit(ServerLevel level, int enchantmentLevel, Entity entity, Vec3 origin, BlockState state) {
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.THIS_ENTITY, entity)
            .withParameter(ENCHANTMENT_LEVEL, enchantmentLevel)
            .withParameter(LootContextParams.ORIGIN, origin)
            .withParameter(LootContextParams.BLOCK_STATE, state)
            .create(HIT_BLOCK);
        return new LootContext.Builder(params).create(null);
    }
}
