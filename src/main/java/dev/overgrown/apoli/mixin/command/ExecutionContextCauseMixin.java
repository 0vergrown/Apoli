package dev.overgrown.apoli.mixin.command;

import dev.overgrown.apoli.attribution.CausedCommand;
import net.minecraft.commands.execution.CommandQueueEntry;
import net.minecraft.commands.execution.ExecutionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ExecutionContext.class)
public abstract class ExecutionContextCauseMixin<T> {

    @ModifyVariable(method = "queueNext", at = @At("HEAD"), argsOnly = true)
    private CommandQueueEntry<T> apoli$keepCause(CommandQueueEntry<T> entry) {
        return CausedCommand.wrap(entry);
    }
}
