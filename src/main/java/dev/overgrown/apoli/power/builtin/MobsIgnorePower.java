package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class MobsIgnorePower extends PowerType<MobsIgnorePower.Config> {
    private static final PowerTypeGate IN_USE = new PowerTypeGate(ApoliIds.MOBS_IGNORE);

    public record Config(
            Optional<EntityCondition> mobCondition,
            Optional<BiEntityCondition> biEntityCondition,
            boolean provokable
    ) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                LoggedOptionalField.of("mob_condition", EntityCondition.CODEC).forGetter(Config::mobCondition),
                LoggedOptionalField.of("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::biEntityCondition),
                Codec.BOOL.optionalFieldOf("provokable", true).forGetter(Config::provokable)
        ).apply(i, Config::new));
    }

    public static boolean ignores(LivingEntity mob, LivingEntity target) {
        if (mob == target || !IN_USE.inUse()) return false;
        PowerContainer container = PowerContainer.of(target);
        if (container == null || container.isEmpty()) return false;
        List<ResourceLocation> powers = container.powersOfType(ApoliIds.MOBS_IGNORE);
        if (powers.isEmpty()) return false;
        Level level = target.level();
        EntityCtx holder = null;
        EntityCtx attacker = null;
        BiEntityCtx pair = null;
        int provoked = -1;
        for (int i = 0, n = powers.size(); i < n; i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !(power.config() instanceof Config config)) continue;
            if (config.provokable()) {
                if (provoked < 0) provoked = provoked(mob, target) ? 1 : 0;
                if (provoked == 1) continue;
            }
            if (power.condition().isPresent()) {
                if (holder == null) holder = EntityCtx.of(target, level);
                if (!power.condition().get().test(holder)) continue;
            }
            if (config.mobCondition().isPresent()) {
                if (attacker == null) attacker = EntityCtx.of(mob, level);
                if (!config.mobCondition().get().test(attacker)) continue;
            }
            if (config.biEntityCondition().isPresent()) {
                if (pair == null) pair = BiEntityCtx.of(target, mob, level);
                if (!config.biEntityCondition().get().test(pair)) continue;
            }
            return true;
        }
        return false;
    }

    private static boolean provoked(LivingEntity mob, LivingEntity target) {
        if (mob.getLastHurtByMob() == target) return true;
        if (!(mob instanceof NeutralMob neutral)) return false;
        UUID angry = neutral.getPersistentAngerTarget();
        return angry != null && angry.equals(target.getUUID());
    }
}
