package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.attribution.DamageTrace;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.condition.context.DamageCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.data.expr.ExprDamageContext;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ModifyProjectileDamageHandler {
    private static final ResourceLocation CANONICAL = Apoli.id("modify_projectile_damage");

    private ModifyProjectileDamageHandler() {}

    public static float modifyAmount(@Nullable LivingEntity shooter, LivingEntity target,
                                     DamageSource source, float amount, Level level) {
        return apply(shooter, target, source, amount, level, true, null);
    }

    static float modifyAmount(@Nullable LivingEntity shooter, LivingEntity target, DamageSource source, float amount,
                              Level level, @Nullable DamageTrace trace) {
        return apply(shooter, target, source, amount, level, true, trace);
    }

    public static float previewAmount(@Nullable LivingEntity shooter, LivingEntity target,
                                      DamageSource source, float amount, Level level) {
        return apply(shooter, target, source, amount, level, false, null);
    }

    private static float apply(@Nullable LivingEntity shooter, LivingEntity target,
                               DamageSource source, float amount, Level level, boolean runActions,
                               @Nullable DamageTrace trace) {
        if (shooter == null && source.getDirectEntity() instanceof Projectile p
            && p.getOwner() instanceof LivingEntity owner) {
            shooter = owner;
        }
        if (shooter == null) return amount;
        if (!isProjectile(source) && !fromActiveProjectile(shooter)) return amount;
        PowerContainer container = PowerContainer.of(shooter);
        if (container == null || container.isEmpty()) return amount;
        List<ResourceLocation> powers = container.powersOfType(CANONICAL);
        boolean transferred = AttributeModifyTransferPower.PROJECTILE_DAMAGE.appliesTo(container);
        if (powers.isEmpty() && !transferred) return amount;

        DamageCtx damageCtx = new DamageCtx(source, target, level, amount);
        List<ModifyProjectileDamagePower.Config> matches = new ArrayList<>();
        List<AttributeModifierHelper.Owned> owned = new ArrayList<>();
        for (int i = 0, n = powers.size(); i < n; i++) {
            ResourceLocation powerId = powers.get(i);
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            if (container.isSuppressed(powerId)) continue;
            if (!(power.config() instanceof ModifyProjectileDamagePower.Config cfg)) continue;
            if (power.condition().isPresent()
                && !power.condition().get().test(new EntityCtx(shooter, level))) continue;
            if (cfg.damageCondition().isPresent()
                && !cfg.damageCondition().get().test(damageCtx)) continue;
            if (cfg.targetCondition().isPresent()
                && !cfg.targetCondition().get().test(new EntityCtx(target, level))) continue;
            matches.add(cfg);
            for (AttributeModifier modifier : AttributeModifierHelper.flatten(cfg.modifier(), cfg.modifiers())) {
                owned.add(new AttributeModifierHelper.Owned(modifier, shooter, container, shooter, target, powerId));
            }
        }
        if (transferred) {
            for (AttributeModifier modifier : AttributeModifyTransferPower.PROJECTILE_DAMAGE.merge(shooter, container, List.of())) {
                owned.add(new AttributeModifierHelper.Owned(modifier, shooter, container, shooter, target));
            }
        }
        if (matches.isEmpty() && owned.isEmpty()) return amount;
        float modified = AttributeModifierHelper.toFloat(AttributeModifierHelper.applyOwned(amount, owned, trace), amount);
        if (trace != null) trace.settle(modified);

        if (runActions) {
            final LivingEntity finalShooter = shooter;
            ExprDamageContext.Previous previous = ExprDamageContext.push(Math.max(0f, modified), amount);
            try {
                for (ModifyProjectileDamagePower.Config cfg : matches) {
                    PowerCause.runConfig(finalShooter, CANONICAL, cfg, () -> {
                        cfg.selfAction().ifPresent(a -> a.run(new EntityCtx(finalShooter, level)));
                        cfg.targetAction().ifPresent(a -> a.run(new EntityCtx(target, level)));
                    });
                }
            } finally {
                previous.restore();
            }
        }
        return Math.max(0f, modified);
    }

    private static boolean isProjectile(DamageSource source) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) return true;
        return source.getDirectEntity() instanceof Projectile;
    }

    private static Projectile activeProjectile;

    public static void beginProjectileContext(Projectile projectile) {
        activeProjectile = projectile;
    }

    public static void endProjectileContext() {
        activeProjectile = null;
    }

    private static boolean fromActiveProjectile(LivingEntity shooter) {
        return activeProjectile != null && activeProjectile.getOwner() == shooter;
    }
}
