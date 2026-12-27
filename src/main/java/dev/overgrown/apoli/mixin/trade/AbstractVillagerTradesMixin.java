package dev.overgrown.apoli.mixin.trade;

import dev.overgrown.apoli.power.builtin.ModifyTradePower;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerTradesMixin implements ModifyTradePower.Merchant {
    @Shadow @Nullable protected MerchantOffers offers;
    @Shadow public abstract MerchantOffers getOffers();
    @Shadow protected abstract void stopTrading();
    @Unique private Map<ResourceLocation, MerchantOffers> apoli$rolledTrades = Map.of();
    @Unique private Map<ResourceLocation, Long> apoli$restockTimes = Map.of();
    @Unique @Nullable private List<MerchantOffer> apoli$ownTrades;
    @Unique private List<MerchantOffer> apoli$shownTrades = List.of();
    @Unique @Nullable private MerchantOffers apoli$filledOffers;

    @Override
    public Map<ResourceLocation, MerchantOffers> apoli$rolledTrades() {
        return this.apoli$rolledTrades;
    }

    @Override
    public Map<ResourceLocation, MerchantOffers> apoli$mutableRolledTrades() {
        if (this.apoli$rolledTrades.isEmpty()) this.apoli$rolledTrades = new LinkedHashMap<>();
        return this.apoli$rolledTrades;
    }

    @Override
    public Map<ResourceLocation, Long> apoli$restockTimes() {
        return this.apoli$restockTimes;
    }

    @Override
    public Map<ResourceLocation, Long> apoli$mutableRestockTimes() {
        if (this.apoli$restockTimes.isEmpty()) this.apoli$restockTimes = new LinkedHashMap<>();
        return this.apoli$restockTimes;
    }

    @Override
    public boolean apoli$showsTrades() {
        return this.apoli$ownTrades != null && this.offers == this.apoli$filledOffers;
    }

    @Override
    public boolean apoli$lostShownTrades() {
        return this.apoli$ownTrades != null && this.offers != this.apoli$filledOffers;
    }

    @Inject(method = "setTradingPlayer", at = @At("HEAD"))
    private void apoli$showTrades(@Nullable Player player, CallbackInfo ci) {
        AbstractVillager self = (AbstractVillager) (Object) this;
        this.apoli$restoreTrades();
        if (player == null || self.level().isClientSide()) return;
        MerchantOffers offers = this.getOffers();
        List<MerchantOffer> shown = ModifyTradePower.view(self, player, offers);
        if (shown == null) return;
        this.apoli$ownTrades = new ArrayList<>(offers);
        this.apoli$shownTrades = shown;
        this.apoli$filledOffers = offers;
        offers.clear();
        offers.addAll(shown);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("HEAD"))
    private void apoli$saveOwnTrades(CompoundTag tag, CallbackInfo ci) {
        this.apoli$swapIn(this.apoli$ownTrades);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void apoli$saveRolledTrades(CompoundTag tag, CallbackInfo ci) {
        if (this.apoli$ownTrades != null) this.apoli$swapIn(this.apoli$shownTrades);
        ModifyTradePower.save((AbstractVillager) (Object) this, tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void apoli$closeBeforeLoading(CompoundTag tag, CallbackInfo ci) {
        if (this.apoli$ownTrades != null) this.stopTrading();
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void apoli$loadRolledTrades(CompoundTag tag, CallbackInfo ci) {
        Map<ResourceLocation, MerchantOffers> loaded = ModifyTradePower.load((AbstractVillager) (Object) this, tag);
        if (!loaded.isEmpty()) this.apoli$rolledTrades = loaded;
        Map<ResourceLocation, Long> times = ModifyTradePower.loadRestockTimes(tag);
        if (!times.isEmpty()) this.apoli$restockTimes = times;
    }

    @Unique
    private void apoli$restoreTrades() {
        if (this.apoli$ownTrades == null) return;
        this.apoli$swapIn(this.apoli$ownTrades);
        this.apoli$forgetShown();
    }

    @Unique
    private void apoli$forgetShown() {
        this.apoli$ownTrades = null;
        this.apoli$shownTrades = List.of();
        this.apoli$filledOffers = null;
    }

    @Unique
    private void apoli$swapIn(@Nullable List<MerchantOffer> trades) {
        if (trades == null || this.offers == null || this.offers != this.apoli$filledOffers) return;
        this.offers.clear();
        this.offers.addAll(trades);
    }
}
