package dev.overgrown.apoli.scale;

import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public interface ScaleHolder {
    @Nullable
    ScaleState apoli$scales();

    ScaleState apoli$scalesOrCreate();

    AABB apoli$makeHitbox();
}
