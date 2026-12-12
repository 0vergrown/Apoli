package dev.overgrown.apoli.mixin.flag;

import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.item.DyeColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Cat.class)
public interface CatCollarInvoker {

    @Invoker("setCollarColor")
    void apoli$setCollarColor(DyeColor color);
}
