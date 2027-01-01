package dev.overgrown.apoli.mixin.modelparts;

import dev.overgrown.apoli.access.IndexedModel;
import dev.overgrown.apoli.client.render.ModelPartIndex;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.EntityModel;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityModel.class)
@OnlyIn(Dist.CLIENT)
public abstract class EntityModelIndexMixin implements IndexedModel {

    @Unique
    @Nullable
    private ModelPartIndex apoli$index;

    @Override
    @Nullable
    public ModelPartIndex apoli$partIndex() {
        return apoli$index;
    }

    @Override
    public void apoli$partIndex(ModelPartIndex index) {
        this.apoli$index = index;
    }
}
