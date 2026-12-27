package dev.overgrown.apoli.action.builtin.entity;

import net.minecraft.world.entity.SlotAccess;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.compat.backpack.BackpackView;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.InventoryType;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.data.ItemStackData;
import dev.overgrown.apoli.data.ProcessMode;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.codec.IdCodecs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;

public final class InventoryAction implements ActionType<EntityCtx, InventoryAction.Cfg> {
    private static final int MOST_STACKS_DROPPED = 64;

    public enum Operation implements StringRepresentable {
        MODIFY("modify"), REPLACE("replace"), DROP("drop");
        public static final Codec<Operation> CODEC = StringRepresentable.fromEnum(Operation::values);
        private final String name;
        Operation(String n) { this.name = n; }
        @Override public String getSerializedName() { return name; }
    }

    public record Cfg(
        Operation operation,
        InventoryType inventoryType,
        Optional<EntityAction> entityAction,
        Optional<ItemCondition> itemCondition,
        Optional<ItemSlot> slot,
        Optional<List<ItemSlot>> slots,
        Optional<ResourceLocation> power,
        ProcessMode processMode,
        int limit,
        Optional<ItemAction> itemAction,
        Optional<ItemStackData> stack,
        boolean mergeNbt,
        boolean throwRandomly,
        boolean retainOwnership,
        Optional<Integer> amount
    ) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Operation.CODEC.optionalFieldOf("operation", Operation.MODIFY).forGetter(Cfg::operation),
            InventoryType.CODEC.optionalFieldOf("inventory_type", InventoryType.INVENTORY).forGetter(Cfg::inventoryType),
            dev.overgrown.apoli.codec.LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Cfg::entityAction),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Cfg::itemCondition),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("slot", ItemSlot.CODEC).forGetter(Cfg::slot),
            dev.overgrown.apoli.codec.LoggedOptionalField.strict("slots", Codec.list(ItemSlot.CODEC)).forGetter(Cfg::slots),
            IdCodecs.ID.optionalFieldOf("power").forGetter(Cfg::power),
            ProcessMode.CODEC.optionalFieldOf("process_mode", ProcessMode.STACKS).forGetter(Cfg::processMode),
            Codec.INT.optionalFieldOf("limit", 0).forGetter(Cfg::limit),
            dev.overgrown.apoli.codec.LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Cfg::itemAction),
            ItemStackData.CODEC.optionalFieldOf("stack").forGetter(Cfg::stack),
            Codec.BOOL.optionalFieldOf("merge_nbt", false).forGetter(Cfg::mergeNbt),
            Codec.BOOL.optionalFieldOf("throw_randomly", false).forGetter(Cfg::throwRandomly),
            Codec.BOOL.optionalFieldOf("retain_ownership", true).forGetter(Cfg::retainOwnership),
            Codec.INT.optionalFieldOf("amount").forGetter(Cfg::amount)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        LivingEntity entity = ctx.living();
        if (entity == null) return;
        cfg.entityAction.ifPresent(a -> a.run(ctx));
        if (cfg.inventoryType == InventoryType.POWER) {
            if (cfg.power.isEmpty()) return;
            ResourceLocation powerId = cfg.power.get();
            SimpleContainer container = InventoryPower.openContainer(entity, powerId);
            if (container == null) return;
            apply(cfg, container, entity, ctx);
            InventoryPower.saveContainer(entity, powerId, container);
            return;
        }
        if (cfg.inventoryType == InventoryType.BACKPACK) {
            BackpackView backpack = Backpacks.view(entity, cfg.power, true);
            if (backpack == null) return;
            apply(cfg, backpack, entity, ctx);
            backpack.commit();
            return;
        }
        if (entity instanceof Player player) {
            int visited = apply(cfg, player.getInventory(), entity, ctx);
            applyToPlayerSlots(cfg, player, ctx, visited);
        } else {
            applyToSlots(cfg, entity, ctx);
        }
    }

    private int apply(Cfg cfg, Container container, LivingEntity entity, EntityCtx ctx) {
        ProcessMode mode = cfg.operation == Operation.MODIFY ? cfg.processMode : ProcessMode.STACKS;
        return InventoryHelper.walk(container, entity, cfg.itemCondition, cfg.slot, cfg.slots, mode, cfg.limit,
            cfg.operation == Operation.REPLACE,
            (idx, stack) -> visit(cfg, SlotAccess.forContainer(container, idx), stack, entity, ctx));
    }

    private void applyToPlayerSlots(Cfg cfg, Player player, EntityCtx ctx, int visited) {
        ProcessMode mode = cfg.operation == Operation.MODIFY ? cfg.processMode : ProcessMode.STACKS;
        InventoryHelper.walkPlayerSlots(player, cfg.itemCondition, cfg.slot, cfg.slots, mode, cfg.limit,
            cfg.operation == Operation.REPLACE, visited,
            (access, stack) -> visit(cfg, access, stack, player, ctx));
    }

    private void applyToSlots(Cfg cfg, LivingEntity entity, EntityCtx ctx) {
        ProcessMode mode = cfg.operation == Operation.MODIFY ? cfg.processMode : ProcessMode.STACKS;
        InventoryHelper.walkEntity(entity, cfg.itemCondition, cfg.slot, cfg.slots, mode, cfg.limit,
            cfg.operation == Operation.REPLACE,
            (access, stack) -> visit(cfg, access, stack, entity, ctx));
    }

    private void visit(Cfg cfg, SlotAccess access, ItemStack stack, LivingEntity entity, EntityCtx ctx) {
        switch (cfg.operation) {
            case MODIFY -> cfg.itemAction.ifPresent(a -> a.run(new ItemCtx(access.get(), ctx.level(), entity, access::set)));
            case REPLACE -> {
                if (cfg.stack.isEmpty()) return;
                ItemStack replacement = cfg.stack.get().stack().copy();
                if (cfg.mergeNbt && stack.hasTag() && replacement.getItem() != Items.AIR) {
                    CompoundTag merged = stack.getTag().copy();
                    if (replacement.hasTag()) merged.merge(replacement.getTag());
                    replacement.setTag(merged);
                }
                access.set(replacement);
                cfg.itemAction.ifPresent(a -> a.run(new ItemCtx(replacement, ctx.level(), entity, access::set)));
            }
            case DROP -> {
                int drop = Math.min(cfg.amount.orElse(stack.getCount()),
                    Math.min(stack.getCount(), stack.getMaxStackSize() * MOST_STACKS_DROPPED));
                ItemCtx dropped = ItemCtx.loose(stack.split(drop), ctx.level(), entity);
                cfg.itemAction.ifPresent(a -> a.run(dropped));
                dropStack(entity, dropped.stack(), cfg.throwRandomly, cfg.retainOwnership);
                access.set(stack);
            }
        }
    }

    private static void dropStack(LivingEntity entity, ItemStack stack, boolean throwRandomly, boolean retainOwnership) {
        while (stack.getCount() > stack.getMaxStackSize()) {
            throwStack(entity, stack.split(stack.getMaxStackSize()), throwRandomly, retainOwnership);
        }
        throwStack(entity, stack, throwRandomly, retainOwnership);
    }

    private static void throwStack(LivingEntity entity, ItemStack stack, boolean throwRandomly, boolean retainOwnership) {
        if (entity instanceof Player player) {
            player.drop(stack, throwRandomly, retainOwnership);
        } else {
            entity.spawnAtLocation(stack);
        }
    }
}
