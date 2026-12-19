package dev.overgrown.apoli.mixin.enchantment;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Player.class)
public interface PlayerImpulseAccessor {
    @Accessor("currentImpulseContextResetGraceTime")
    int apoli$getImpulseGraceTime();

    @Accessor("currentImpulseContextResetGraceTime")
    void apoli$setImpulseGraceTime(int ticks);
}
