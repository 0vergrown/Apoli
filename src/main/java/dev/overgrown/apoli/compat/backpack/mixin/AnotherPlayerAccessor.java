package dev.overgrown.apoli.compat.backpack.mixin;

import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BackpackContext.AnotherPlayer.class)
public interface AnotherPlayerAccessor {

    @Accessor("otherPlayer")
    Player apoli$otherPlayer();
}
