package dev.overgrown.apoli.mixin.modelparts;

import dev.overgrown.apoli.access.ModelPartStates;
import dev.overgrown.apoli.data.ModelPartTimeline;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
public abstract class LivingEntityModelPartStatesMixin implements ModelPartStates {

    @Unique
    @Nullable
    private ModelPartTimeline.State apoli$drawnParts;
    @Unique
    @Nullable
    private ModelPartTimeline.State apoli$simulatedParts;

    @Override
    @Nullable
    public ModelPartTimeline.State apoli$modelPartState(int timeline) {
        return timeline == ModelPartTimeline.DRAWN ? apoli$drawnParts : apoli$simulatedParts;
    }

    @Override
    public void apoli$modelPartState(int timeline, @Nullable ModelPartTimeline.State state) {
        if (timeline == ModelPartTimeline.DRAWN) apoli$drawnParts = state;
        else apoli$simulatedParts = state;
    }
}
