package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class GuiSlotCondition implements ConditionType<EntityCtx, GuiSlotCondition.Cfg> {
    public record Cfg(String slot, Optional<ItemCondition> itemCondition, Comparison comparison, Expression compareTo) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("slot").forGetter(Cfg::slot),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Cfg::itemCondition),
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER_EQUAL).forGetter(Cfg::comparison),
            Expression.INT_OR_EXPR.optionalFieldOf("compare_to", Expression.constant(1)).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        GuiMenu menu = GuiPower.openMenu(ctx.entity());
        if (menu == null) return false;
        int count = 0;
        int[] slots = menu.layout().slotsNamed(cfg.slot());
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = menu.guiSlot(slots[i]).getItem();
            if (stack.isEmpty()) continue;
            if (cfg.itemCondition().isPresent()
                && !cfg.itemCondition().get().test(new ItemCtx(stack, ctx.level(), menu.player()))) continue;
            count += stack.getCount();
        }
        return cfg.comparison().compare(count, cfg.compareTo().eval(ctx.entity()));
    }
}
