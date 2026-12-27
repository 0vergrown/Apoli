package dev.overgrown.apoli.compat.forge.mixin;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Deque;

@Mixin(targets = "net.minecraftforge.common.ForgeHooks", remap = false)
public abstract class ForgeHooksMixin {
    @Shadow
    @Final
    private static ThreadLocal<Deque<?>> lootContext;

    @WrapMethod(method = "readPoolName", remap = false)
    private static String apoli$readPoolName(JsonObject json, Operation<String> original) {
        Deque<?> loading = lootContext.get();
        if (loading != null && !loading.isEmpty()) return original.call(json);
        return json.has("name") ? GsonHelper.getAsString(json, "name") : "custom#" + json.hashCode();
    }
}
