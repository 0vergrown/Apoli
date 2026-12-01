package dev.overgrown.apoli.mixin.item;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SlotPositionAccessor {

    @Mutable
    @Accessor("x")
    void apoli$setX(int x);

    @Mutable
    @Accessor("y")
    void apoli$setY(int y);
}
