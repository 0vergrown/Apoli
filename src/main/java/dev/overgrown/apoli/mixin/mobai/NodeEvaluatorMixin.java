package dev.overgrown.apoli.mixin.mobai;

import dev.overgrown.apoli.mobai.ResolvedPath;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.jetbrains.annotations.Nullable;

/** Resolves the mob's apoli:mob_pathing config once per pathfinding run. */
@Mixin(NodeEvaluator.class)
public abstract class NodeEvaluatorMixin implements ResolvedPath.Holder {
    @Unique @Nullable
    private ResolvedPath apoli$path;

    @Inject(method = "prepare", at = @At("TAIL"))
    private void apoli$resolve(PathNavigationRegion region, Mob mob, CallbackInfo ci) {
        apoli$path = ResolvedPath.of(mob);
    }

    @Inject(method = "done", at = @At("HEAD"))
    private void apoli$drop(CallbackInfo ci) {
        apoli$path = null;
    }

    @Override
    @Nullable
    public ResolvedPath apoli$resolvedPath() {
        return apoli$path;
    }
}
