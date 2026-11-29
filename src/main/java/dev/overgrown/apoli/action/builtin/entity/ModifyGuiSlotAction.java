package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ItemStackData;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class ModifyGuiSlotAction implements ActionType<EntityCtx, ModifyGuiSlotAction.Cfg> {

    public enum Operation implements StringRepresentable {
        SET("set"), ADD("add"), CONSUME("consume"), CLEAR("clear");

        public static final Codec<Operation> CODEC = StringRepresentable.fromEnum(Operation::values);

        private final String name;

        Operation(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Cfg(String slot, Operation operation, Optional<ItemStack> item, Optional<Expression> count) {
        private static DataResult<Cfg> validate(Cfg cfg) {
            return cfg.item.isEmpty() && (cfg.operation == Operation.SET || cfg.operation == Operation.ADD)
                ? DataResult.error(() -> "\"" + cfg.operation.getSerializedName() + "\" needs an \"item\"")
                : DataResult.success(cfg);
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            Codec.STRING.fieldOf("slot").forGetter(Cfg::slot),
            Operation.CODEC.fieldOf("operation").forGetter(Cfg::operation),
            LoggedOptionalField.strict("item", ItemStackData.CODEC.xmap(ItemStackData::stack, ItemStackData::new))
                .forGetter(Cfg::item),
            LoggedOptionalField.strict("count", Expression.INT_OR_EXPR).forGetter(Cfg::count)
        ).apply(i, Cfg::new)).flatXmap(Cfg::validate, DataResult::success);
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        GuiMenu menu = GuiPower.openMenu(player);
        if (menu == null) return;
        List<GuiMenu.GuiSlot> slots = menu.slotsNamed(cfg.slot());
        int count = Math.max(0, cfg.count().isPresent() ? cfg.count().get().evalInt(player)
            : cfg.item().isPresent() && cfg.operation() != Operation.CONSUME ? cfg.item().get().getCount() : 1);
        switch (cfg.operation()) {
            case CLEAR -> slots.forEach(slot -> slot.set(ItemStack.EMPTY));
            case SET -> {
                ItemStack item = cfg.item().get();
                for (GuiMenu.GuiSlot slot : slots) {
                    slot.set(item.copyWithCount(Math.min(count, slot.capacity(item))));
                }
            }
            case ADD -> add(slots, cfg.item().get(), count);
            case CONSUME -> consume(slots, cfg.item(), count);
        }
    }

    private static void add(List<GuiMenu.GuiSlot> slots, ItemStack item, int count) {
        int room = 0;
        for (GuiMenu.GuiSlot slot : slots) room += room(slot, item);
        if (room < count) return;
        int left = count;
        for (int pass = 0; pass < 2; pass++) {
            for (GuiMenu.GuiSlot slot : slots) {
                if (left <= 0) return;
                if (slot.hasItem() != (pass == 0)) continue;
                int put = Math.min(left, room(slot, item));
                if (put <= 0) continue;
                slot.set(item.copyWithCount(slot.getItem().getCount() + put));
                left -= put;
            }
        }
    }

    static int room(GuiMenu.GuiSlot slot, ItemStack item) {
        ItemStack held = slot.getItem();
        if (!held.isEmpty() && !ItemStackData.sameData(held, item)) return 0;
        return Math.max(0, slot.capacity(item) - held.getCount());
    }

    private static void consume(List<GuiMenu.GuiSlot> slots, Optional<ItemStack> item, int count) {
        int held = 0;
        for (GuiMenu.GuiSlot slot : slots) {
            if (matches(slot.getItem(), item)) held += slot.getItem().getCount();
        }
        if (held < count) return;
        int left = count;
        for (GuiMenu.GuiSlot slot : slots) {
            if (left <= 0) return;
            if (!matches(slot.getItem(), item)) continue;
            left -= slot.remove(left).getCount();
        }
    }

    private static boolean matches(ItemStack stack, Optional<ItemStack> item) {
        if (stack.isEmpty()) return false;
        if (item.isEmpty()) return true;
        return ItemStackData.hasData(item.get()) ? ItemStackData.sameData(stack, item.get()) : stack.is(item.get().getItem());
    }
}
