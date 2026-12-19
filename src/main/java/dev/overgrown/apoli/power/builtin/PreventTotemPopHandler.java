package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.condition.context.DamageCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.mixin.damage.LivingEntityLastHurtAccessor;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

public final class PreventTotemPopHandler {
    private PreventTotemPopHandler() {}

    public static boolean blocks(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel level)) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return false;
        List<ResourceLocation> powers = container.powersOfType(PreventTotemPopPower.CANONICAL);
        if (powers.isEmpty()) return false;

        EntityCtx entityCtx = null;
        DamageCtx damageCtx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !(power.config() instanceof PreventTotemPopPower.Config cfg)) continue;
            if (power.condition().isPresent()) {
                if (entityCtx == null) entityCtx = new EntityCtx(entity, level);
                if (!power.condition().get().test(entityCtx)) continue;
            }
            if (cfg.damageCondition().isPresent()) {
                if (damageCtx == null) {
                    float amount = ((LivingEntityLastHurtAccessor) entity).apoli$getLastHurt();
                    damageCtx = new DamageCtx(source, entity, level, amount);
                }
                if (!cfg.damageCondition().get().test(damageCtx)) continue;
            }
            return true;
        }
        return false;
    }
}
