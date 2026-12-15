package dev.overgrown.apoli.mixin.mobai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface MobGoalsAccessor {
    @Accessor("goalSelector")
    GoalSelector apoli$goalSelector();

    @Accessor("targetSelector")
    GoalSelector apoli$targetSelector();
}
