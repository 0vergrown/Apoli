package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.builtin.entity.InventoryHelper;
import dev.overgrown.apoli.compat.backpack.BackpackView;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.InventoryType;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.data.ProcessMode;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.codec.IdCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;

public final class InventoryCondition implements ConditionType<EntityCtx, InventoryCondition.Cfg> {
    public record Cfg(
        Optional<List<InventoryType>> inventoryTypes,
        ProcessMode processMode,
        Optional<ItemCondition> itemCondition,
        Optional<List<ItemSlot>> slots,
        Optional<ItemSlot> slot,
        Optional<ResourceLocation> power,
        Comparison comparison,
        int compareTo
    ) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            InventoryType.LIST_OR_SINGLE.optionalFieldOf("inventory_types").forGetter(Cfg::inventoryTypes),
            ProcessMode.CODEC.optionalFieldOf("process_mode", ProcessMode.ITEMS).forGetter(Cfg::processMode),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Cfg::itemCondition),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("slots", Codec.list(ItemSlot.CODEC)).forGetter(Cfg::slots),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("slot", ItemSlot.CODEC).forGetter(Cfg::slot),
            IdCodecs.ID.optionalFieldOf("power").forGetter(Cfg::power),
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER).forGetter(Cfg::comparison),
            Codec.INT.optionalFieldOf("compare_to", 0).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    private static final List<InventoryType> DEFAULT_TYPES = List.of(InventoryType.INVENTORY);
    private static final InventoryHelper.SlotVisitor COUNT_ONLY_SLOT = (access, stack) -> {};

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        LivingEntity entity = ctx.living();
        if (entity == null) return false;
        List<InventoryType> types = cfg.inventoryTypes.orElse(DEFAULT_TYPES);
        long count = 0L;

        if (types.contains(InventoryType.INVENTORY)) {
            if (entity instanceof Player player) {
                count += InventoryHelper.count(player.getInventory(), player, cfg.itemCondition, cfg.slot, cfg.slots,
                    cfg.processMode);
                count += InventoryHelper.countPlayerSlots(player, cfg.itemCondition, cfg.slot, cfg.slots,
                    cfg.processMode);
            } else {
                count += InventoryHelper.walkEntity(entity, cfg.itemCondition, cfg.slot, cfg.slots, cfg.processMode, 0,
                    false, COUNT_ONLY_SLOT);
            }
        }
        if (types.contains(InventoryType.POWER) && cfg.power.isPresent()) {
            SimpleContainer container = InventoryPower.openContainer(entity, cfg.power.get());
            if (container != null) {
                count += InventoryHelper.count(container, entity, cfg.itemCondition, cfg.slot, cfg.slots,
                    cfg.processMode);
            }
        }
        if (types.contains(InventoryType.BACKPACK)) {
            BackpackView backpack = Backpacks.view(entity, cfg.power, false);
            if (backpack != null) {
                count += InventoryHelper.count(backpack, entity, cfg.itemCondition, cfg.slot, cfg.slots,
                    cfg.processMode);
            }
        }
        return cfg.comparison.compare(count, cfg.compareTo);
    }
}
