package dev.overgrown.apoli.mixin.sleep;

import net.minecraft.world.entity.animal.Fox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Fox.class)
public interface FoxSleepingInvoker {
    @Invoker("setSleeping")
    void apoli$setSleeping(boolean sleeping);
}
