package dev.overgrown.apoli.mixin.mobai;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.mobai.ResolvedPath;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:mob_pathing jump/drop heights and block rules (walkable / blocked / avoid). */
@Mixin(WalkNodeEvaluator.class)
public abstract class WalkNodeEvaluatorMixin {
    @Unique
    private ResolvedPath apoli$path() {
        return ((ResolvedPath.Holder) this).apoli$resolvedPath();
    }

    @ModifyExpressionValue(method = "getNeighbors", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(F)I"))
    private int apoli$jumpSteps(int original) {
        ResolvedPath p = apoli$path();
        return p != null && p.jump > original ? p.jump : original;
    }

    @ModifyReturnValue(method = "getMobJumpHeight", at = @At("RETURN"))
    private double apoli$maxStepUp(double original) {
        ResolvedPath p = apoli$path();
        return p != null && p.jump > 0 ? Math.max(original, p.jump + 0.125D) : original;
    }

    @ModifyExpressionValue(method = "findAcceptedNode", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;getMaxFallDistance()I"))
    private int apoli$dropHeight(int original) {
        ResolvedPath p = apoli$path();
        return p != null && p.drop >= 0 ? p.drop : original;
    }

    @ModifyReturnValue(method = "getBlockPathType(Lnet/minecraft/world/level/BlockGetter;III)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;", at = @At("RETURN"))
    private BlockPathTypes apoli$blockedCells(BlockPathTypes original, @Local(argsOnly = true, ordinal = 0) int x,
                                      @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        ResolvedPath p = apoli$path();
        if (p == null || p.config.blocked().isEmpty() || original == BlockPathTypes.BLOCKED) return original;
        return p.isBlocked(x, y, z) ? BlockPathTypes.BLOCKED : original;
    }

    @ModifyReturnValue(method = "findAcceptedNode", at = @At("RETURN"))
    private Node apoli$blockRules(Node node) {
        if (node == null || node.costMalus < 0.0F) return node;
        ResolvedPath p = apoli$path();
        if (p == null || !p.hasBlockRules()) return node;
        int x = node.x, y = node.y, z = node.z;
        if (p.isBlocked(x, y, z)) return null;
        BlockPathTypes type = node.type;
        boolean needsFloor = type != BlockPathTypes.OPEN && type != BlockPathTypes.WATER && type != BlockPathTypes.LAVA;
        if (needsFloor && !p.isWalkableFloor(x, y, z)) return null;
        if (!p.config.avoid().isEmpty()) {
            float penalty = p.avoidPenalty(x, y, z);
            if (penalty < 0.0F) return null;
            if (penalty > node.costMalus) node.costMalus = penalty;
        }
        return node;
    }
}
