package dev.overgrown.apoli.compat.pointblank.mixin;

import com.vicmatskiv.pointblank.client.GunClientState;
import com.vicmatskiv.pointblank.item.AmmoCount;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GunClientState.class)
public interface GunClientStateAccessor {

    @Accessor("ammoCount")
    AmmoCount apoli$ammoCount();

    @Accessor("lastSyncTime")
    void apoli$setLastSyncTime(long time);
}
