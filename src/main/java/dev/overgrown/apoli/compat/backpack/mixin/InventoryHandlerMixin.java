package dev.overgrown.apoli.compat.backpack.mixin;

import dev.overgrown.apoli.compat.backpack.TrackedInventory;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryHandler.class)
public abstract class InventoryHandlerMixin implements TrackedInventory {
    @Unique
    private static final int apoli$FILL_LASTS = 100;

    @Unique
    private int apoli$revision;

    @Unique
    private double apoli$fill;

    @Unique
    private int apoli$fillRevision;

    @Unique
    private long apoli$fillTime;

    @Unique
    private boolean apoli$fillKnown;

    @Inject(method = "onContentsChanged", at = @At("HEAD"))
    private void apoli$countChange(int slot, CallbackInfo ci) {
        apoli$revision++;
    }

    @Inject(method = "setBaseSlotLimit", at = @At("HEAD"))
    private void apoli$countLimitChange(int limit, CallbackInfo ci) {
        apoli$revision++;
    }

    @Override
    public int apoli$revision() {
        return apoli$revision;
    }

    @Override
    public double apoli$knownFill(long now) {
        long age = now - apoli$fillTime;
        return apoli$fillKnown && apoli$fillRevision == apoli$revision && age >= 0 && age < apoli$FILL_LASTS ? apoli$fill : -1;
    }

    @Override
    public void apoli$rememberFill(double fill, long now) {
        apoli$fill = fill;
        apoli$fillTime = now;
        apoli$fillRevision = apoli$revision;
        apoli$fillKnown = true;
    }
}
