package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public final class VelocityImmunityPower extends PowerType<VelocityImmunityPower.Config> {
    public record Config(boolean entity, boolean bientity, Optional<BiEntityCondition> bientityCondition) {
        private boolean blocks(BiEntityCtx ctx) {
            return bientity && (bientityCondition.isEmpty() || bientityCondition.get().test(ctx));
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("entity", true).forGetter(Config::entity),
            Codec.BOOL.optionalFieldOf("bientity", true).forGetter(Config::bientity),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition)
        ).apply(i, Config::new));
    }

    public static boolean blocks(Entity entity) {
        return PowerLookup.holdsType(entity, ApoliIds.VELOCITY_IMMUNITY)
            && PowerLookup.anyActive(entity, ApoliIds.VELOCITY_IMMUNITY, Config.class, Config::entity);
    }

    public static boolean blocks(Entity actor, Entity target) {
        return PowerLookup.holdsType(target, ApoliIds.VELOCITY_IMMUNITY)
            && PowerLookup.anyActive(target, ApoliIds.VELOCITY_IMMUNITY, Config.class, Config::blocks,
                new BiEntityCtx(actor, target, target.level()));
    }
}
