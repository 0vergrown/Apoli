package dev.overgrown.apoli.mixin.modelparts;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.access.NamedModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelPart.class)
@OnlyIn(Dist.CLIENT)
public abstract class ModelPartNameMixin implements NamedModelPart {

    @Unique
    @Nullable
    private String apoli$name;

    @ModifyReturnValue(method = "getChild", at = @At("RETURN"))
    private ModelPart apoli$rememberName(ModelPart child, @Local(argsOnly = true) String name) {
        ModelPartNameMixin named = (ModelPartNameMixin) (Object) child;
        if (named.apoli$name == null) named.apoli$name = name;
        return child;
    }

    @Override
    @Nullable
    public String apoli$partName() {
        return apoli$name;
    }
}
