package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.ApoliMenus;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;

public final class EnderChestAction implements ActionType<EntityCtx, EmptyCfg> {
    @Override
    public MapCodec<EmptyCfg> codec() {
        return MapCodec.unit(EmptyCfg.INSTANCE);
    }

    @Override
    public void run(EmptyCfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof Player player)) return;
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        MenuProvider provider = new SimpleMenuProvider(
            (id, inv, p) -> ChestMenu.threeRows(id, inv, player.getEnderChestInventory()),
            Component.translatable("container.enderchest"));
        ApoliMenus.open(serverPlayer, provider);
    }
}
