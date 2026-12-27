package dev.overgrown.apoli.mixin.command;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.attribution.PowerCause;
import net.minecraft.server.ServerFunctionManager;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Deque;

@Mixin(ServerFunctionManager.QueuedCommand.class)
public abstract class QueuedCommandCauseMixin {

    @Unique
    private PowerCause.@Nullable Frame apoli$cause;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void apoli$keepCause(CallbackInfo ci) {
        if (PowerCause.tracking()) apoli$cause = PowerCause.current();
    }

    @WrapMethod(method = "execute")
    private void apoli$runWithCause(ServerFunctionManager manager, Deque<ServerFunctionManager.QueuedCommand> queue, int limit,
                                    ServerFunctionManager.@Nullable TraceCallbacks tracer, Operation<Void> original) {
        boolean attributed = PowerCause.push(apoli$cause);
        try {
            original.call(manager, queue, limit, tracer);
        } finally {
            if (attributed) PowerCause.pop();
        }
    }
}
