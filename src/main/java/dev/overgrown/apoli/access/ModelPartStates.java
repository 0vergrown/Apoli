package dev.overgrown.apoli.access;

import dev.overgrown.apoli.data.ModelPartTimeline;
import org.jetbrains.annotations.Nullable;

public interface ModelPartStates {

    @Nullable
    ModelPartTimeline.State apoli$modelPartState(int timeline);

    void apoli$modelPartState(int timeline, @Nullable ModelPartTimeline.State state);
}
