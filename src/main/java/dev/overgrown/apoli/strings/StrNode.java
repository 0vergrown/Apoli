package dev.overgrown.apoli.strings;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public interface StrNode {
    Object eval(@Nullable Entity entity, @Nullable Level level);
}
