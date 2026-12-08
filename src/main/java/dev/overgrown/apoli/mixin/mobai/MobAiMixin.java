package dev.overgrown.apoli.mixin.mobai;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.mobai.MobAiState;
import dev.overgrown.apoli.mobai.MobPathingPower;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Holds the per-mob mob AI state; applies apoli:mob_pathing "penalties". */
@Mixin(Mob.class)
public abstract class MobAiMixin implements MobAiState.Holder {
    @Unique
    private MobAiState apoli$state;

    @Override
    public MobAiState apoli$mobAiState() {
        MobAiState s = apoli$state;
        if (s == null) {
            s = new MobAiState();
            apoli$state = s;
        }
        return s;
    }

    @ModifyReturnValue(method = "getPathfindingMalus", at = @At("RETURN"))
    private float apoli$nodePenalty(float original, @Local(argsOnly = true) BlockPathTypes type) {
        MobPathingPower.Config cfg = MobPathingPower.config((Mob) (Object) this);
        if (cfg != null) {
            Float p = cfg.penaltyFor(type);
            if (p != null) return p;
        }
        return original;
    }
}
