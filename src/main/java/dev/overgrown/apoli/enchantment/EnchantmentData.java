package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.EnchantmentEffectComponents.Effects;
import dev.overgrown.apoli.enchantment.effects.EnchantmentEntityEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentLocationBasedEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentValueEffect;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class EnchantmentData {
    public static final TagKey<Enchantment> CURSE = tag("curse");

    public static final Codec<EnchantmentData> CODEC = RecordCodecBuilder.create(i -> i.group(
        ExtraCodecs.COMPONENT.fieldOf("description").forGetter(EnchantmentData::description),
        EnchantmentDefinition.CODEC.forGetter(EnchantmentData::definition),
        LoggedOptionalField.strict("exclusive_set", IdSet.codec(Registries.ENCHANTMENT)).forGetter(EnchantmentData::exclusiveSet),
        LoggedOptionalField.strict("effects", EnchantmentEffectComponents.CODEC, Effects.EMPTY).forGetter(EnchantmentData::effects)
    ).apply(i, EnchantmentData::new));

    private final Component description;
    private final EnchantmentDefinition definition;
    private final Optional<IdSet<Enchantment>> exclusiveSet;
    private final Effects effects;
    private final EquipmentSlot[] slots;
    private Enchantment enchantment;
    private Holder<Enchantment> holder;

    public EnchantmentData(Component description, EnchantmentDefinition definition, Optional<IdSet<Enchantment>> exclusiveSet, Effects effects) {
        this.description = description;
        this.definition = definition;
        this.exclusiveSet = exclusiveSet;
        this.effects = effects;
        this.slots = definition.equipmentSlots();
    }

    public static TagKey<Enchantment> tag(String path) {
        return TagKey.create(Registries.ENCHANTMENT, new net.minecraft.resources.ResourceLocation(path));
    }

    @Nullable
    public static EnchantmentData of(@Nullable Enchantment enchantment) {
        return enchantment == null ? null : ((EnchantmentDataAccess) enchantment).apoli$data();
    }

    public static boolean acceptsAtTable(Enchantment enchantment, ItemStack stack, boolean accepted) {
        EnchantmentData data = of(enchantment);
        if (data == null || accepted != enchantment.category.canEnchant(stack.getItem())) return accepted;
        return data.definition().isPrimaryItem(stack);
    }

    void bind(Enchantment enchantment) {
        this.enchantment = enchantment;
        this.holder = BuiltInRegistries.ENCHANTMENT.wrapAsHolder(enchantment);
    }

    public Component description() {
        return description;
    }

    public EnchantmentDefinition definition() {
        return definition;
    }

    public Optional<IdSet<Enchantment>> exclusiveSet() {
        return exclusiveSet;
    }

    public Effects effects() {
        return effects;
    }

    public EquipmentSlot[] slots() {
        return slots;
    }

    public Enchantment enchantment() {
        return enchantment;
    }

    public Holder<Enchantment> holder() {
        return holder;
    }

    public boolean is(TagKey<Enchantment> tag) {
        return holder != null && holder.is(tag);
    }

    public boolean isCurse() {
        return is(CURSE);
    }

    public boolean excludes(Enchantment other) {
        return exclusiveSet.isPresent() && exclusiveSet.get().contains(BuiltInRegistries.ENCHANTMENT.wrapAsHolder(other));
    }

    public boolean matchingSlot(EquipmentSlot slot) {
        return definition.matchingSlot(slot);
    }

    public Component fullname(int level) {
        MutableComponent name = description.copy();
        ComponentUtils.mergeStyles(name, Style.EMPTY.withColor(isCurse() ? ChatFormatting.RED : ChatFormatting.GRAY));
        if (level != 1 || definition.maxLevel() != 1) {
            name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + level));
        }
        return name;
    }

    public boolean isImmuneToDamage(ServerLevel level, int enchantmentLevel, Entity entity, DamageSource source) {
        List<ConditionalEffect<Unit>> immunities = effects.list(EnchantmentEffectComponents.DAMAGE_IMMUNITY);
        if (immunities.isEmpty()) return false;
        LootContext context = EnchantmentContexts.damage(level, enchantmentLevel, entity, source);
        for (ConditionalEffect<Unit> immunity : immunities) {
            if (immunity.matches(context)) return true;
        }
        return false;
    }

    public void modifyDamageProtection(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat value) {
        modifyDamageFilteredValue(EnchantmentEffectComponents.DAMAGE_PROTECTION, level, enchantmentLevel, entity, source, value);
    }

    public void modifyDurabilityChange(ServerLevel level, int enchantmentLevel, ItemStack stack, MutableFloat value) {
        modifyItemFilteredCount(EnchantmentEffectComponents.ITEM_DAMAGE, level, enchantmentLevel, stack, value);
    }

    public void modifyAmmoCount(ServerLevel level, int enchantmentLevel, ItemStack stack, MutableFloat value) {
        modifyItemFilteredCount(EnchantmentEffectComponents.AMMO_USE, level, enchantmentLevel, stack, value);
    }

    public void modifyPiercingCount(ServerLevel level, int enchantmentLevel, ItemStack stack, MutableFloat value) {
        modifyItemFilteredCount(EnchantmentEffectComponents.PROJECTILE_PIERCING, level, enchantmentLevel, stack, value);
    }

    public void modifyBlockExperience(ServerLevel level, int enchantmentLevel, ItemStack stack, MutableFloat value) {
        modifyItemFilteredCount(EnchantmentEffectComponents.BLOCK_EXPERIENCE, level, enchantmentLevel, stack, value);
    }

    public void modifyMobExperience(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.MOB_EXPERIENCE, level, enchantmentLevel, entity, value);
    }

    public void modifyDurabilityToRepairFromXp(ServerLevel level, int enchantmentLevel, ItemStack stack, MutableFloat value) {
        modifyItemFilteredCount(EnchantmentEffectComponents.REPAIR_WITH_XP, level, enchantmentLevel, stack, value);
    }

    public void modifyTridentReturnToOwnerAcceleration(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.TRIDENT_RETURN_ACCELERATION, level, enchantmentLevel, entity, value);
    }

    public void modifyTridentSpinAttackStrength(RandomSource random, int enchantmentLevel, MutableFloat value) {
        modifyUnfilteredValue(EnchantmentEffectComponents.TRIDENT_SPIN_ATTACK_STRENGTH, random, enchantmentLevel, value);
    }

    public void modifyFishingTimeReduction(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.FISHING_TIME_REDUCTION, level, enchantmentLevel, entity, value);
    }

    public void modifyFishingLuckBonus(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.FISHING_LUCK_BONUS, level, enchantmentLevel, entity, value);
    }

    public void modifyDamage(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat value) {
        modifyDamageFilteredValue(EnchantmentEffectComponents.DAMAGE, level, enchantmentLevel, entity, source, value);
    }

    public void modifyFallBasedDamage(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat value) {
        modifyDamageFilteredValue(EnchantmentEffectComponents.SMASH_DAMAGE_PER_FALLEN_BLOCK, level, enchantmentLevel, entity, source, value);
    }

    public void modifyKnockback(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat value) {
        modifyDamageFilteredValue(EnchantmentEffectComponents.KNOCKBACK, level, enchantmentLevel, entity, source, value);
    }

    public void modifyArmorEffectiveness(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, DamageSource source, MutableFloat value) {
        modifyDamageFilteredValue(EnchantmentEffectComponents.ARMOR_EFFECTIVENESS, level, enchantmentLevel, entity, source, value);
    }

    public void modifyProjectileCount(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.PROJECTILE_COUNT, level, enchantmentLevel, entity, value);
    }

    public void modifyProjectileSpread(ServerLevel level, int enchantmentLevel, ItemStack stack, Entity entity, MutableFloat value) {
        modifyEntityFilteredValue(EnchantmentEffectComponents.PROJECTILE_SPREAD, level, enchantmentLevel, entity, value);
    }

    public void modifyCrossbowChargeTime(RandomSource random, int enchantmentLevel, MutableFloat value) {
        modifyUnfilteredValue(EnchantmentEffectComponents.CROSSBOW_CHARGE_TIME, random, enchantmentLevel, value);
    }

    public void doPostAttack(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, EnchantmentTarget target, Entity entity, DamageSource source) {
        for (TargetedConditionalEffect<EnchantmentEntityEffect> effect : effects.list(EnchantmentEffectComponents.POST_ATTACK)) {
            if (target == effect.enchanted()) doPostAttack(effect, level, enchantmentLevel, item, entity, source);
        }
    }

    public static void doPostAttack(TargetedConditionalEffect<EnchantmentEntityEffect> effect, ServerLevel level, int enchantmentLevel,
                                    EnchantedItemInUse item, Entity entity, DamageSource source) {
        if (!effect.matches(EnchantmentContexts.damage(level, enchantmentLevel, entity, source))) return;
        Entity affected = switch (effect.affected()) {
            case ATTACKER -> source.getEntity();
            case DAMAGING_ENTITY -> source.getDirectEntity();
            case VICTIM -> entity;
        };
        if (affected != null) effect.effect().apply(level, enchantmentLevel, item, affected, affected.position());
    }

    public void tick(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity) {
        List<ConditionalEffect<EnchantmentEntityEffect>> list = effects.list(EnchantmentEffectComponents.TICK);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.entity(level, enchantmentLevel, entity, entity.position());
        for (ConditionalEffect<EnchantmentEntityEffect> effect : list) {
            if (effect.matches(context)) effect.effect().apply(level, enchantmentLevel, item, entity, entity.position());
        }
    }

    public void onProjectileSpawned(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity) {
        List<ConditionalEffect<EnchantmentEntityEffect>> list = effects.list(EnchantmentEffectComponents.PROJECTILE_SPAWNED);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.entity(level, enchantmentLevel, entity, entity.position());
        for (ConditionalEffect<EnchantmentEntityEffect> effect : list) {
            if (effect.matches(context)) effect.effect().apply(level, enchantmentLevel, item, entity, entity.position());
        }
    }

    public void onHitBlock(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position, BlockState state) {
        List<ConditionalEffect<EnchantmentEntityEffect>> list = effects.list(EnchantmentEffectComponents.HIT_BLOCK);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.blockHit(level, enchantmentLevel, entity, position, state);
        for (ConditionalEffect<EnchantmentEntityEffect> effect : list) {
            if (effect.matches(context)) effect.effect().apply(level, enchantmentLevel, item, entity, position);
        }
    }

    public void runLocationChangedEffects(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, LivingEntity living) {
        EquipmentSlot slot = item.inSlot();
        if (slot == null) return;
        Map<Enchantment, Set<EnchantmentLocationBasedEffect>> active = ((LocationEffectsAccess) living).apoli$activeLocationDependentEnchantments();
        if (!matchingSlot(slot)) {
            Set<EnchantmentLocationBasedEffect> removed = active.remove(enchantment);
            if (removed != null) removed.forEach(effect -> effect.onDeactivated(item, living, living.position(), enchantmentLevel));
            return;
        }
        Set<EnchantmentLocationBasedEffect> set = active.get(enchantment);
        for (ConditionalEffect<EnchantmentLocationBasedEffect> conditional : effects.list(EnchantmentEffectComponents.LOCATION_CHANGED)) {
            EnchantmentLocationBasedEffect effect = conditional.effect();
            boolean wasActive = set != null && set.contains(effect);
            LootContext context = EnchantmentContexts.location(level, enchantmentLevel, living, wasActive);
            if (conditional.matches(context)) {
                if (!wasActive) {
                    if (set == null) {
                        set = new it.unimi.dsi.fastutil.objects.ObjectArraySet<>();
                        active.put(enchantment, set);
                    }
                    set.add(effect);
                }
                effect.onChangedBlock(level, enchantmentLevel, item, living, living.position(), !wasActive);
            } else if (set != null && set.remove(effect)) {
                effect.onDeactivated(item, living, living.position(), enchantmentLevel);
            }
        }
        if (set != null && set.isEmpty()) active.remove(enchantment);
    }

    public void stopLocationBasedEffects(int enchantmentLevel, EnchantedItemInUse item, LivingEntity living) {
        if (item.inSlot() == null) return;
        Set<EnchantmentLocationBasedEffect> removed = ((LocationEffectsAccess) living).apoli$activeLocationDependentEnchantments().remove(enchantment);
        if (removed != null) {
            for (EnchantmentLocationBasedEffect effect : removed) effect.onDeactivated(item, living, living.position(), enchantmentLevel);
        }
    }

    private void modifyUnfilteredValue(EffectComponent<EnchantmentValueEffect> component, RandomSource random, int enchantmentLevel, MutableFloat value) {
        EnchantmentValueEffect effect = effects.get(component);
        if (effect != null) value.setValue(effect.process(enchantmentLevel, random, value.floatValue()));
    }

    private void modifyItemFilteredCount(EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> component, ServerLevel level,
                                         int enchantmentLevel, ItemStack stack, MutableFloat value) {
        List<ConditionalEffect<EnchantmentValueEffect>> list = effects.list(component);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.item(level, enchantmentLevel, stack);
        for (ConditionalEffect<EnchantmentValueEffect> effect : list) {
            if (effect.matches(context)) value.setValue(effect.effect().process(enchantmentLevel, level.getRandom(), value.floatValue()));
        }
    }

    private void modifyEntityFilteredValue(EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> component, ServerLevel level,
                                           int enchantmentLevel, Entity entity, MutableFloat value) {
        List<ConditionalEffect<EnchantmentValueEffect>> list = effects.list(component);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.entity(level, enchantmentLevel, entity, entity.position());
        for (ConditionalEffect<EnchantmentValueEffect> effect : list) {
            if (effect.matches(context)) value.setValue(effect.effect().process(enchantmentLevel, EnchantmentHooks.random(entity), value.floatValue()));
        }
    }

    private void modifyDamageFilteredValue(EffectComponent<List<ConditionalEffect<EnchantmentValueEffect>>> component, ServerLevel level,
                                           int enchantmentLevel, Entity entity, DamageSource source, MutableFloat value) {
        List<ConditionalEffect<EnchantmentValueEffect>> list = effects.list(component);
        if (list.isEmpty()) return;
        LootContext context = EnchantmentContexts.damage(level, enchantmentLevel, entity, source);
        for (ConditionalEffect<EnchantmentValueEffect> effect : list) {
            if (effect.matches(context)) value.setValue(effect.effect().process(enchantmentLevel, EnchantmentHooks.random(entity), value.floatValue()));
        }
    }
}
