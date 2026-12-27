package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.DamageCtx;
import dev.overgrown.apoli.data.BiEntitySide;
import dev.overgrown.apoli.mixin.damage.LivingEntityLastHurtAccessor;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class DeathMessageHandler {
    private DeathMessageHandler() {}

    public static Component modify(LivingEntity victim, DamageSource source, Component original) {
        Entity killer = killer(victim, source);
        Component message = killer == null ? null : message(killer, BiEntitySide.ACTOR, victim, killer, source);
        if (message == null) message = message(victim, BiEntitySide.TARGET, victim, killer, source);
        return message == null ? original : message;
    }

    public static boolean announced(LivingEntity victim, DamageSource source) {
        Entity killer = killer(victim, source);
        return !clears(victim, BiEntitySide.TARGET, victim, killer, source)
            && (killer == null || !clears(killer, BiEntitySide.ACTOR, victim, killer, source));
    }

    private static @Nullable Entity killer(LivingEntity victim, DamageSource source) {
        Entity killer = source.getEntity() != null ? source.getEntity() : victim.getKillCredit();
        return killer == victim ? null : killer;
    }

    private static @Nullable Component message(Entity holder, BiEntitySide role, LivingEntity victim,
                                               @Nullable Entity killer, DamageSource source) {
        List<ModifyDeathMessagePower.Config> powers = powers(holder);
        for (int i = 0; i < powers.size(); i++) {
            ModifyDeathMessagePower.Config power = powers.get(i);
            if (power.message().isEmpty() || !applies(power, role, victim, killer, source)) continue;
            Component message = power.message().get().fill(holder, victim, killer);
            if (message != null) return message;
        }
        return null;
    }

    private static boolean clears(Entity holder, BiEntitySide role, LivingEntity victim,
                                  @Nullable Entity killer, DamageSource source) {
        List<ModifyDeathMessagePower.Config> powers = powers(holder);
        for (int i = 0; i < powers.size(); i++) {
            ModifyDeathMessagePower.Config power = powers.get(i);
            if (power.clear() && applies(power, role, victim, killer, source)) return true;
        }
        return false;
    }

    private static List<ModifyDeathMessagePower.Config> powers(Entity holder) {
        return PowerLookup.active(holder, ApoliIds.MODIFY_DEATH_MESSAGE, ModifyDeathMessagePower.Config.class);
    }

    private static boolean applies(ModifyDeathMessagePower.Config power, BiEntitySide role, LivingEntity victim,
                                   @Nullable Entity killer, DamageSource source) {
        if (!power.covers(role)) return false;
        if (power.damageCondition().isPresent()) {
            float amount = ((LivingEntityLastHurtAccessor) victim).apoli$getLastHurt();
            if (!power.damageCondition().get().test(new DamageCtx(source, victim, victim.level(), amount))) return false;
        }
        return power.biEntityCondition().isEmpty()
            || killer != null && power.biEntityCondition().get().test(new BiEntityCtx(killer, victim, victim.level()));
    }
}
