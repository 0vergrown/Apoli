package dev.overgrown.apoli.compat.forge.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.client.ClientResolvedPowers;
import dev.overgrown.apoli.power.builtin.ModifyFovPower;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraftforge.client.event.ComputeFovModifierEvent", remap = false)
@Environment(EnvType.CLIENT)
public abstract class ComputeFovModifierEventMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/client/event/ComputeFovModifierEvent;setNewFovModifier(F)V", remap = false), remap = false)
    private float apoli$fovEffectScale(float scaled, @Local(argsOnly = true) Player player, @Local(argsOnly = true) float modifier) {
        if (ClientResolvedPowers.isEmpty() || !(player instanceof AbstractClientPlayer self)) return scaled;
        return ModifyFovPower.ignoresEffectScale(self, ClientResolvedPowers::isActive) ? modifier : scaled;
    }
}
