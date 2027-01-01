package dev.overgrown.apoli.mixin.modelparts;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.AgeableListModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AgeableListModel.class)
@OnlyIn(Dist.CLIENT)
public interface AgeableListModelBabyAccessor {

    @Accessor("scaleHead")
    boolean apoli$scaleHead();

    @Accessor("babyYHeadOffset")
    float apoli$babyYHeadOffset();

    @Accessor("babyZHeadOffset")
    float apoli$babyZHeadOffset();

    @Accessor("babyHeadScale")
    float apoli$babyHeadScale();

    @Accessor("babyBodyScale")
    float apoli$babyBodyScale();

    @Accessor("bodyYOffset")
    float apoli$bodyYOffset();
}
