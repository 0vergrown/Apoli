package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.DamageCondition;
import dev.overgrown.apoli.condition.context.DamageCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.mixin.damage.LivingEntityLastHurtAccessor;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

public final class ActionOnTotemPopPower extends PowerType<ActionOnTotemPopPower.Config> {
    public record Config(EntityAction entityAction, Optional<DamageCondition> damageCondition) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            EntityAction.CODEC.fieldOf("entity_action").forGetter(Config::entityAction),
            LoggedOptionalField.strict("damage_condition", DamageCondition.CODEC).forGetter(Config::damageCondition)
        ).apply(i, Config::new));
    }

    public static void fire(LivingEntity holder, DamageSource source) {
        if (!(holder.level() instanceof ServerLevel level)) return;
        PowerLookup.forEach(holder, ApoliIds.ACTION_ON_TOTEM_POP, Config.class, cfg -> {
            if (cfg.damageCondition().isPresent()) {
                float amount = ((LivingEntityLastHurtAccessor) holder).apoli$getLastHurt();
                if (!cfg.damageCondition().get().test(new DamageCtx(source, holder, level, amount))) return;
            }
            cfg.entityAction().run(new EntityCtx(holder, level));
        });
    }
}
