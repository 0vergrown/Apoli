package dev.overgrown.apoli.access;

import dev.overgrown.apoli.client.render.ModelPartIndex;
import org.jetbrains.annotations.Nullable;

public interface IndexedModel {

    @Nullable
    ModelPartIndex apoli$partIndex();

    void apoli$partIndex(ModelPartIndex index);
}
