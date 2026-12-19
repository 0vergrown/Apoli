package dev.overgrown.apoli.enchantment;

import com.mojang.datafixers.util.Pair;
import dev.overgrown.apoli.enchantment.effects.EnchantmentAttributeEffect;
import dev.overgrown.apoli.enchantment.effects.EnchantmentValueEffect;
import dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class EnchantmentEngine {
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();
    private static final ListTag NO_TAGS = new ListTag();
    private static final Object MISSING = new Object();
    private static final Map<String, Object> BY_ID = new ConcurrentHashMap<>();

    private static volatile boolean active;
    private static volatile boolean ticking;

    private EnchantmentEngine() {}

    @FunctionalInterface
    public interface Visitor {
        void accept(EnchantmentData data, int level);
    }

    @FunctionalInterface
    public interface SlotVisitor {
        void accept(EnchantmentData data, int level, EnchantedItemInUse item);
    }

    public static boolean active() {
        return active;
    }

    public static void refresh(boolean anyData, boolean anyTick) {
        BY_ID.clear();
        active = anyData;
        ticking = anyData && anyTick;
    }

    public static boolean drives(@Nullable Enchantment enchantment) {
        return active && EnchantmentData.of(enchantment) != null;
    }

    @Nullable
    public static Enchantment enchantment(String id) {
        Object cached = BY_ID.get(id);
        if (cached == null) {
            ResourceLocation location = ResourceLocation.tryParse(id);
            Enchantment found = location == null ? null : BuiltInRegistries.ENCHANTMENT.get(location);
            cached = found == null ? MISSING : found;
            BY_ID.put(id, cached);
        }
        return cached == MISSING ? null : (Enchantment) cached;
    }

    public static ListTag baseTags(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("Enchantments", Tag.TAG_LIST) ? tag.getList("Enchantments", Tag.TAG_COMPOUND) : NO_TAGS;
    }

    private static void visit(ListTag tags, Visitor visitor) {
        for (int i = 0; i < tags.size(); i++) {
            CompoundTag entry = tags.getCompound(i);
            EnchantmentData data = EnchantmentData.of(enchantment(entry.getString("id")));
            if (data == null) continue;
            int level = Mth.clamp(entry.getInt("lvl"), 0, 255);
            if (level > 0) visitor.accept(data, level);
        }
    }

    public static void runIterationOnItem(ItemStack stack, Visitor visitor) {
        if (!active) return;
        ListTag tags = ModifyEnchantmentLevelHandler.hintedTags(stack, baseTags(stack));
        if (!tags.isEmpty()) visit(tags, visitor);
    }

    public static void runIterationOnItem(ItemStack stack, EquipmentSlot slot, LivingEntity living, SlotVisitor visitor) {
        if (!active) return;
        if (stack.isEmpty() && !ModifyEnchantmentLevelHandler.isHolder(living)) return;
        ListTag tags = ModifyEnchantmentLevelHandler.tagsFor(living, stack, baseTags(stack));
        if (tags.isEmpty()) return;
        EnchantedItemInUse item = null;
        for (int i = 0; i < tags.size(); i++) {
            CompoundTag entry = tags.getCompound(i);
            EnchantmentData data = EnchantmentData.of(enchantment(entry.getString("id")));
            if (data == null || !data.matchingSlot(slot)) continue;
            int level = Mth.clamp(entry.getInt("lvl"), 0, 255);
            if (level <= 0) continue;
            if (item == null) item = new EnchantedItemInUse(stack, slot, living);
            visitor.accept(data, level, item);
        }
    }

    public static void runIterationOnEquipment(LivingEntity living, SlotVisitor visitor) {
        if (!active) return;
        for (EquipmentSlot slot : SLOTS) runIterationOnItem(living.getItemBySlot(slot), slot, living, visitor);
    }

    public static int processDurabilityChange(ServerLevel level, ItemStack stack, int amount) {
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(stack, (data, i) -> data.modifyDurabilityChange(level, i, stack, value));
        return value.intValue();
    }

    public static int processAmmoUse(ServerLevel level, ItemStack weapon, ItemStack ammo, int amount) {
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(weapon, (data, i) -> data.modifyAmmoCount(level, i, ammo, value));
        return value.intValue();
    }

    public static int processBlockExperience(ServerLevel level, ItemStack stack, int amount) {
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(stack, (data, i) -> data.modifyBlockExperience(level, i, stack, value));
        return value.intValue();
    }

    public static int processMobExperience(ServerLevel level, @Nullable Entity killer, Entity victim, int amount) {
        if (!(killer instanceof LivingEntity living)) return amount;
        MutableFloat value = new MutableFloat(amount);
        runIterationOnEquipment(living, (data, i, item) -> data.modifyMobExperience(level, i, item.itemStack(), victim, value));
        return value.intValue();
    }

    public static boolean isImmuneToDamage(ServerLevel level, LivingEntity living, DamageSource source) {
        MutableBoolean value = new MutableBoolean();
        runIterationOnEquipment(living, (data, i, item) -> value.setValue(value.isTrue() || data.isImmuneToDamage(level, i, living, source)));
        return value.isTrue();
    }

    public static float getDamageProtection(ServerLevel level, LivingEntity living, DamageSource source) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnEquipment(living, (data, i, item) -> data.modifyDamageProtection(level, i, item.itemStack(), living, source, value));
        return value.floatValue();
    }

    public static float modifyDamage(ServerLevel level, ItemStack weapon, Entity target, DamageSource source, float amount) {
        ModifyEnchantmentLevelHandler.hintAttacker(weapon, source);
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(weapon, (data, i) -> data.modifyDamage(level, i, weapon, target, source, value));
        return value.floatValue();
    }

    public static float modifyFallBasedDamage(ServerLevel level, ItemStack weapon, Entity target, DamageSource source, float amount) {
        ModifyEnchantmentLevelHandler.hintAttacker(weapon, source);
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(weapon, (data, i) -> data.modifyFallBasedDamage(level, i, weapon, target, source, value));
        return value.floatValue();
    }

    public static float modifyArmorEffectiveness(ServerLevel level, ItemStack weapon, Entity target, DamageSource source, float amount) {
        ModifyEnchantmentLevelHandler.hintAttacker(weapon, source);
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(weapon, (data, i) -> data.modifyArmorEffectiveness(level, i, weapon, target, source, value));
        return value.floatValue();
    }

    public static float damageAfterArmor(LivingEntity target, DamageSource source, float amount, float armor, float toughness) {
        if (!active || !(target.level() instanceof ServerLevel level)) return Float.NaN;
        ItemStack weapon = EnchantmentHooks.weaponOf(source.getDirectEntity());
        if (weapon == null || weapon.isEmpty()) return Float.NaN;
        float reduction = Mth.clamp(armor - amount / (2.0F + toughness / 4.0F), armor * 0.2F, 20.0F) / 25.0F;
        float effective = modifyArmorEffectiveness(level, weapon, target, source, reduction);
        if (effective == reduction) return Float.NaN;
        return amount * (1.0F - Mth.clamp(effective, 0.0F, 1.0F));
    }

    public static float modifyKnockback(ServerLevel level, ItemStack weapon, Entity target, DamageSource source, float amount) {
        ModifyEnchantmentLevelHandler.hintAttacker(weapon, source);
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(weapon, (data, i) -> data.modifyKnockback(level, i, weapon, target, source, value));
        return value.floatValue();
    }

    public static void doPostAttackEffects(ServerLevel level, Entity target, DamageSource source) {
        ItemStack weapon = source.getEntity() instanceof LivingEntity attacker ? attacker.getMainHandItem() : null;
        doPostAttackEffectsWithItemSource(level, target, source, weapon);
    }

    public static void doPostAttackEffectsWithItemSource(ServerLevel level, Entity target, DamageSource source, @Nullable ItemStack weapon) {
        if (!active) return;
        if (target instanceof LivingEntity victim) {
            runIterationOnEquipment(victim, (data, i, item) -> data.doPostAttack(level, i, item, EnchantmentTarget.VICTIM, target, source));
        }
        if (weapon != null && source.getEntity() instanceof LivingEntity attacker) {
            runIterationOnItem(weapon, EquipmentSlot.MAINHAND, attacker, (data, i, item) -> data.doPostAttack(level, i, item, EnchantmentTarget.ATTACKER, target, source));
        }
    }

    public static void runLocationChangedEffects(ServerLevel level, LivingEntity living) {
        runIterationOnEquipment(living, (data, i, item) -> data.runLocationChangedEffects(level, i, item, living));
    }

    public static void runLocationChangedEffects(ServerLevel level, ItemStack stack, LivingEntity living, EquipmentSlot slot) {
        runIterationOnItem(stack, slot, living, (data, i, item) -> data.runLocationChangedEffects(level, i, item, living));
    }

    public static void stopLocationBasedEffects(LivingEntity living) {
        runIterationOnEquipment(living, (data, i, item) -> data.stopLocationBasedEffects(i, item, living));
    }

    public static void stopLocationBasedEffects(ItemStack stack, LivingEntity living, EquipmentSlot slot) {
        runIterationOnItem(stack, slot, living, (data, i, item) -> data.stopLocationBasedEffects(i, item, living));
    }

    public static void tickEffects(ServerLevel level, LivingEntity living) {
        if (!ticking) return;
        runIterationOnEquipment(living, (data, i, item) -> data.tick(level, i, item, living));
    }

    public static int getEnchantmentLevel(Enchantment enchantment, LivingEntity living) {
        int best = 0;
        for (ItemStack stack : enchantment.getSlotItems(living).values()) {
            int level = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
            if (level > best) best = level;
        }
        return best;
    }

    public static int processProjectileCount(ServerLevel level, ItemStack weapon, Entity shooter, int count) {
        MutableFloat value = new MutableFloat(count);
        runIterationOnItem(weapon, (data, i) -> data.modifyProjectileCount(level, i, weapon, shooter, value));
        return Math.max(0, value.intValue());
    }

    public static float processProjectileSpread(ServerLevel level, ItemStack weapon, Entity shooter, float spread) {
        MutableFloat value = new MutableFloat(spread);
        runIterationOnItem(weapon, (data, i) -> data.modifyProjectileSpread(level, i, weapon, shooter, value));
        return Math.max(0.0F, value.floatValue());
    }

    public static int getPiercingCount(ServerLevel level, ItemStack weapon, ItemStack ammo) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnItem(weapon, (data, i) -> data.modifyPiercingCount(level, i, ammo, value));
        return Math.max(0, value.intValue());
    }

    public static void onProjectileSpawned(ServerLevel level, ItemStack weapon, AbstractArrow arrow, Consumer<Item> onBreak) {
        LivingEntity owner = arrow.getOwner() instanceof LivingEntity living ? living : null;
        EnchantedItemInUse item = new EnchantedItemInUse(weapon, null, owner, onBreak);
        runIterationOnItem(weapon, (data, i) -> data.onProjectileSpawned(level, i, item, arrow));
    }

    public static void onHitBlock(ServerLevel level, ItemStack stack, @Nullable LivingEntity owner, Entity entity, @Nullable EquipmentSlot slot,
                                  Vec3 position, BlockState state, Consumer<Item> onBreak) {
        EnchantedItemInUse item = new EnchantedItemInUse(stack, slot, owner, onBreak);
        runIterationOnItem(stack, (data, i) -> data.onHitBlock(level, i, item, entity, position, state));
    }

    public static int modifyDurabilityToRepairFromXp(ServerLevel level, ItemStack stack, int amount) {
        MutableFloat value = new MutableFloat(amount);
        runIterationOnItem(stack, (data, i) -> data.modifyDurabilityToRepairFromXp(level, i, stack, value));
        return Math.max(0, value.intValue());
    }

    public static float processEquipmentDropChance(ServerLevel level, LivingEntity victim, DamageSource source, float chance) {
        MutableFloat value = new MutableFloat(chance);
        RandomSource random = victim.getRandom();
        runIterationOnEquipment(victim, (data, i, item) -> applyDrops(data, level, i, victim, source, EnchantmentTarget.VICTIM, random, value));
        if (source.getEntity() instanceof LivingEntity attacker) {
            runIterationOnEquipment(attacker, (data, i, item) -> applyDrops(data, level, i, victim, source, EnchantmentTarget.ATTACKER, random, value));
        }
        return value.floatValue();
    }

    private static void applyDrops(EnchantmentData data, ServerLevel level, int enchantmentLevel, LivingEntity victim, DamageSource source,
                                   EnchantmentTarget enchanted, RandomSource random, MutableFloat value) {
        List<TargetedConditionalEffect<EnchantmentValueEffect>> drops = data.effects().list(EnchantmentEffectComponents.EQUIPMENT_DROPS);
        if (drops.isEmpty()) return;
        LootContext context = EnchantmentContexts.damage(level, enchantmentLevel, victim, source);
        for (TargetedConditionalEffect<EnchantmentValueEffect> effect : drops) {
            if (effect.enchanted() == enchanted && effect.affected() == EnchantmentTarget.VICTIM && effect.matches(context)) {
                value.setValue(effect.effect().process(enchantmentLevel, random, value.floatValue()));
            }
        }
    }

    public static void forEachModifier(ItemStack stack, EquipmentSlot slot, BiConsumer<Attribute, AttributeModifier> consumer) {
        if (!active) return;
        ListTag tags = ModifyEnchantmentLevelHandler.enchantmentTags(stack, baseTags(stack));
        if (tags.isEmpty()) return;
        visit(tags, (data, i) -> {
            List<EnchantmentAttributeEffect> attributes = data.effects().list(EnchantmentEffectComponents.ATTRIBUTES);
            if (attributes.isEmpty() || !data.matchingSlot(slot)) return;
            for (EnchantmentAttributeEffect effect : attributes) {
                Attribute attribute = effect.attribute();
                if (attribute != null) consumer.accept(attribute, effect.modifier(i, slot));
            }
        });
    }

    public static int getFishingLuckBonus(ServerLevel level, ItemStack stack, Entity entity) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnItem(stack, (data, i) -> data.modifyFishingLuckBonus(level, i, stack, entity, value));
        return Math.max(0, value.intValue());
    }

    public static float getFishingTimeReduction(ServerLevel level, ItemStack stack, Entity entity) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnItem(stack, (data, i) -> data.modifyFishingTimeReduction(level, i, stack, entity, value));
        return Math.max(0.0F, value.floatValue());
    }

    public static int getTridentReturnToOwnerAcceleration(ServerLevel level, ItemStack stack, Entity entity) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnItem(stack, (data, i) -> data.modifyTridentReturnToOwnerAcceleration(level, i, stack, entity, value));
        return Math.max(0, value.intValue());
    }

    public static float modifyCrossbowChargingTime(ItemStack stack, LivingEntity living, float time) {
        return modifyCrossbowChargingTime(stack, living.getRandom(), time);
    }

    public static float modifyCrossbowChargingTime(ItemStack stack, RandomSource random, float time) {
        MutableFloat value = new MutableFloat(time);
        runIterationOnItem(stack, (data, i) -> data.modifyCrossbowChargeTime(random, i, value));
        return Math.max(0.0F, value.floatValue());
    }

    public static float getTridentSpinAttackStrength(ItemStack stack, LivingEntity living) {
        MutableFloat value = new MutableFloat(0.0F);
        runIterationOnItem(stack, (data, i) -> data.modifyTridentSpinAttackStrength(living.getRandom(), i, value));
        return value.floatValue();
    }

    public static boolean hasTag(ItemStack stack, TagKey<Enchantment> tag) {
        ListTag tags = ModifyEnchantmentLevelHandler.enchantmentTags(stack, baseTags(stack));
        for (int i = 0; i < tags.size(); i++) {
            CompoundTag entry = tags.getCompound(i);
            if (Mth.clamp(entry.getInt("lvl"), 0, 255) <= 0) continue;
            Enchantment enchantment = enchantment(entry.getString("id"));
            if (enchantment == null) continue;
            EnchantmentData data = EnchantmentData.of(enchantment);
            if (data != null ? data.is(tag) : BuiltInRegistries.ENCHANTMENT.wrapAsHolder(enchantment).is(tag)) return true;
        }
        return false;
    }

    public static boolean has(ItemStack stack, EffectComponent<?> component) {
        MutableBoolean value = new MutableBoolean(false);
        runIterationOnItem(stack, (data, i) -> {
            if (data.effects().has(component)) value.setTrue();
        });
        return value.booleanValue();
    }

    public static <T> Optional<T> pickHighestLevel(ItemStack stack, EffectComponent<List<T>> component) {
        Pair<List<T>, Integer> pair = getHighestLevel(stack, component);
        if (pair == null) return Optional.empty();
        List<T> list = pair.getFirst();
        int level = pair.getSecond();
        return Optional.of(list.get(Math.min(level, list.size()) - 1));
    }

    @Nullable
    public static <T> Pair<T, Integer> getHighestLevel(ItemStack stack, EffectComponent<T> component) {
        MutableObject<Pair<T, Integer>> value = new MutableObject<>();
        runIterationOnItem(stack, (data, i) -> {
            if (value.getValue() == null || value.getValue().getSecond() < i) {
                T found = data.effects().get(component);
                if (found != null) value.setValue(Pair.of(found, i));
            }
        });
        return value.getValue();
    }

    public static Optional<EnchantedItemInUse> getRandomItemWith(EffectComponent<?> component, LivingEntity living, Predicate<ItemStack> predicate) {
        if (!active) return Optional.empty();
        List<EnchantedItemInUse> list = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = living.getItemBySlot(slot);
            if (!predicate.test(stack)) continue;
            ListTag tags = ModifyEnchantmentLevelHandler.tagsFor(living, stack, baseTags(stack));
            for (int i = 0; i < tags.size(); i++) {
                CompoundTag entry = tags.getCompound(i);
                EnchantmentData data = EnchantmentData.of(enchantment(entry.getString("id")));
                if (data == null || Mth.clamp(entry.getInt("lvl"), 0, 255) <= 0) continue;
                if (data.effects().has(component) && data.matchingSlot(slot)) list.add(new EnchantedItemInUse(stack, slot, living));
            }
        }
        return Util.getRandomSafe(list, living.getRandom());
    }
}
