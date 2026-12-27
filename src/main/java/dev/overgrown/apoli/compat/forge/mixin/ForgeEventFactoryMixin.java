package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.power.builtin.ModifyHarvestHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraftforge.event.ForgeEventFactory", remap = false)
public abstract class ForgeEventFactoryMixin {
    @ModifyReturnValue(method = "doPlayerHarvestCheck", at = @At("RETURN"), remap = false)
    private static boolean apoli$modifyHarvest(boolean allowed, Player player, BlockState state) {
        Boolean forced = ModifyHarvestHandler.modify(player, state);
        return forced == null ? allowed : forced;
    }
}
