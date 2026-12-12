package dev.overgrown.apoli.gui;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.strings.FilledMenuProvider;
import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.strings.StrInterp;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.MenuType;

public final class ApoliMenus {
    public static final ExtendedScreenHandlerType<GuiMenu> GUI =
        new ExtendedScreenHandlerType<>((id, inventory, buf) -> GuiMenu.client(id, inventory, GuiOpenData.read(buf)));

    private ApoliMenus() {}

    public static MenuType<GuiMenu> gui() {
        return GUI;
    }

    public static void register() {
        Registry.register(BuiltInRegistries.MENU, Apoli.id("gui"), GUI);
    }

    public static void open(ServerPlayer player, MenuProvider provider) {
        Component title = provider.getDisplayName();
        MenuProvider shown = title != null && !(provider instanceof ExtendedScreenHandlerFactory) && StrInterp.hasTemplate(title)
            ? new FilledMenuProvider(provider, StrFill.component(title, player)) : provider;
        open(player, () -> player.openMenu(shown));
    }

    public static void open(ServerPlayer player, Runnable opener) {
        if (player.containerMenu instanceof GuiMenu menu && menu.closing()) {
            player.server.tell(new TickTask(player.server.getTickCount(), () -> {
                if (player.isAlive() && !player.hasDisconnected()) open(player, opener);
            }));
            return;
        }
        if (player.containerMenu != player.inventoryMenu) player.doCloseContainer();
        opener.run();
    }

    public static void openGui(ServerPlayer player, Component title, GuiOpenData data, MenuConstructor factory) {
        Component shownTitle = StrFill.component(title, player);
        player.openMenu(new ExtendedScreenHandlerFactory() {
            @Override
            public void writeScreenOpeningData(ServerPlayer opener, FriendlyByteBuf buf) {
                data.write(buf);
            }

            @Override
            public Component getDisplayName() {
                return shownTitle;
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
                return factory.createMenu(id, inventory, opener);
            }
        });
    }
}
