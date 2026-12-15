package dev.overgrown.apoli.mixin.trade;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.ModifyTradePower;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public abstract class VillagerTradesMixin {
    @Shadow private int numberOfRestocksToday;

    @ModifyExpressionValue(method = "mobInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/trading/MerchantOffers;isEmpty()Z"))
    private boolean apoli$tradeWithoutOwnOffers(boolean empty, @Local(argsOnly = true) Player player) {
        Villager self = (Villager) (Object) this;
        return empty && (self.level().isClientSide() || !ModifyTradePower.opensEmpty(self, player));
    }

    @ModifyReturnValue(method = "needsToRestock", at = @At("RETURN"))
    private boolean apoli$rolledNeedRestock(boolean original) {
        return original || ModifyTradePower.needsRestock((Villager) (Object) this);
    }

    @Inject(method = "updateDemand", at = @At("TAIL"))
    private void apoli$rolledDemand(CallbackInfo ci) {
        ModifyTradePower.forJobSite((Villager) (Object) this, MerchantOffer::updateDemand);
    }

    @Inject(method = "restock", at = @At("TAIL"))
    private void apoli$restockRolled(CallbackInfo ci) {
        ModifyTradePower.restockAtJobSite((Villager) (Object) this);
    }

    @Inject(method = "catchUpDemand", at = @At("HEAD"))
    private void apoli$catchUpRolled(CallbackInfo ci) {
        if (this.numberOfRestocksToday < 2) ModifyTradePower.forJobSite((Villager) (Object) this, MerchantOffer::resetUses);
    }
}
