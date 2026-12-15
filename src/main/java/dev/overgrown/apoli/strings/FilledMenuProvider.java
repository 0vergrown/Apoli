package dev.overgrown.apoli.strings;

import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jetbrains.annotations.Nullable;

public record FilledMenuProvider(MenuProvider provider, Component title) implements MenuProvider {
    @Override
    public Component getDisplayName() {
        return title;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return provider.createMenu(id, inventory, player);
    }

    @Override
    public boolean shouldCloseCurrentScreen() {
        return provider.shouldCloseCurrentScreen();
    }
}
