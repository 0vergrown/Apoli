package dev.overgrown.apoli.compat.forge.mixin.client;

import dev.overgrown.apoli.client.ClientResolvedPowers;
import dev.overgrown.apoli.power.builtin.ModifyFovPower;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(AbstractClientPlayer.class)
@Environment(EnvType.CLIENT)
public abstract class AbstractClientPlayerFovMixin {
    @ModifyArg(method = "getFieldOfViewModifier", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/client/ForgeHooksClient;getFieldOfViewModifier(Lnet/minecraft/world/entity/player/Player;F)F", remap = false), index = 1)
    private float apoli$modifyFov(float modifier) {
        if (ClientResolvedPowers.isEmpty()) return modifier;
        return ModifyFovPower.apply((AbstractClientPlayer) (Object) this, modifier, ClientResolvedPowers::isActive);
    }
}
