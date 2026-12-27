package dev.overgrown.apoli.compat.backpack.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.compat.backpack.LockableUpgrades;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ISlotLimitUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeAccessModifier;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(UpgradeHandler.class)
public abstract class UpgradeHandlerMixin implements LockableUpgrades {

    @Shadow
    @Final
    private Map<Integer, IUpgradeWrapper> slotWrappers;

    @Shadow
    public abstract void refreshWrappersThatImplementAndTypeWrappers();

    @Unique
    private long apoli$lockedSlots;

    @Unique
    private int apoli$lockedUntil;

    @WrapOperation(method = "getListOfWrappersThatImplement", at = @At(value = "INVOKE",
        target = "Lnet/p3pp3rf1y/sophisticatedcore/upgrades/IUpgradeWrapper;isEnabled()Z"))
    private boolean apoli$keepLockedOff(IUpgradeWrapper wrapper, Operation<Boolean> original,
                                        @Local(argsOnly = true) Class<?> kind) {
        return original.call(wrapper) && (apoli$lockedSlots == 0L || apoli$holdsContents(kind) || !apoli$isLocked(wrapper));
    }

    @Unique
    private static boolean apoli$holdsContents(Class<?> kind) {
        return kind == ISlotLimitUpgrade.class || kind == IUpgradeAccessModifier.class;
    }

    @Unique
    private boolean apoli$isLocked(IUpgradeWrapper wrapper) {
        for (Map.Entry<Integer, IUpgradeWrapper> entry : slotWrappers.entrySet()) {
            if (entry.getValue() != wrapper) continue;
            int slot = entry.getKey();
            return slot < Long.SIZE && (apoli$lockedSlots & 1L << slot) != 0L;
        }
        return false;
    }

    @Override
    public void apoli$lock(long slots, int until) {
        apoli$lockedUntil = until;
        if (apoli$lockedSlots == slots) return;
        apoli$lockedSlots = slots;
        refreshWrappersThatImplementAndTypeWrappers();
    }

    @Override
    public long apoli$lockedSlots() {
        return apoli$lockedSlots;
    }

    @Override
    public int apoli$lockedUntil() {
        return apoli$lockedUntil;
    }
}
