package dev.overgrown.apoli.compat.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.overgrown.apoli.compat.backpack.BackpackMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.OptionalInt;
import java.util.function.Consumer;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;", at = @At("HEAD"))
    private void apoli$noteOpenScreen(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData,
                                      CallbackInfoReturnable<OptionalInt> cir,
                                      @Share("apoli$screenOpen") LocalBooleanRef screenOpen) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        screenOpen.set(self.containerMenu != self.inventoryMenu);
    }

    @ModifyExpressionValue(method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/MenuProvider;createMenu(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/inventory/AbstractContainerMenu;"))
    private AbstractContainerMenu apoli$preventBackpack(AbstractContainerMenu menu,
                                                        @Share("apoli$screenOpen") LocalBooleanRef screenOpen) {
        return BackpackMenus.allow((ServerPlayer) (Object) this, menu, screenOpen.get());
    }
}
