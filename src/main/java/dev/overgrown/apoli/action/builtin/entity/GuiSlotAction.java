package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class GuiSlotAction implements ActionType<EntityCtx, GuiSlotAction.Cfg> {
    public record Cfg(String slot, ItemAction itemAction) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("slot").forGetter(Cfg::slot),
            ItemAction.CODEC.fieldOf("item_action").forGetter(Cfg::itemAction)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        GuiMenu menu = GuiPower.openMenu(player);
        if (menu == null) return;
        for (GuiMenu.GuiSlot slot : menu.slotsNamed(cfg.slot())) {
            ItemStack stack = slot.getItem();
            cfg.itemAction().run(new ItemCtx(stack, ctx.level(), player, slot::set));
            if (slot.getItem() == stack && stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
    }
}
