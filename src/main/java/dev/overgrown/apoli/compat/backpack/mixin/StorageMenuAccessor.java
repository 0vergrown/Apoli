package dev.overgrown.apoli.compat.backpack.mixin;

import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StorageContainerMenuBase.class)
public interface StorageMenuAccessor {

    @Accessor("player")
    Player apoli$player();
}
