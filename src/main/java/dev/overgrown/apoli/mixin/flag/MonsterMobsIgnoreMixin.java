package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.power.builtin.MobsIgnorePower;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Monster.class)
public abstract class MonsterMobsIgnoreMixin {

    @ModifyReturnValue(method = "isPreventingPlayerRest", at = @At("RETURN"))
    private boolean apoli$mobsIgnore(boolean original, Player player) {
        return original && !MobsIgnorePower.ignores((Monster) (Object) this, player);
    }
}
