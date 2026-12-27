package dev.overgrown.apoli.attribution;

import net.minecraft.commands.execution.CommandQueueEntry;
import net.minecraft.commands.execution.EntryAction;
import net.minecraft.commands.execution.ExecutionContext;
import net.minecraft.commands.execution.Frame;

public record CausedCommand<T>(EntryAction<T> action, PowerCause.Frame cause) implements EntryAction<T> {

    public static <T> CommandQueueEntry<T> wrap(CommandQueueEntry<T> entry) {
        if (!PowerCause.tracking()) return entry;
        PowerCause.Frame cause = PowerCause.current();
        return cause == null ? entry : new CommandQueueEntry<>(entry.frame(), new CausedCommand<>(entry.action(), cause));
    }

    @Override
    public void execute(ExecutionContext<T> context, Frame frame) {
        boolean attributed = PowerCause.push(cause);
        try {
            action.execute(context, frame);
        } finally {
            if (attributed) PowerCause.pop();
        }
    }
}
