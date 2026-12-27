package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.DamageCondition;
import dev.overgrown.apoli.data.BiEntitySide;
import dev.overgrown.apoli.data.message.DeathMessage;
import dev.overgrown.apoli.power.PowerType;

import java.util.Optional;

public final class ModifyDeathMessagePower extends PowerType<ModifyDeathMessagePower.Config> {
    public record Config(
        boolean clear,
        Optional<DeathMessage> message,
        Optional<BiEntitySide> side,
        Optional<BiEntityCondition> biEntityCondition,
        Optional<DamageCondition> damageCondition
    ) {
        boolean covers(BiEntitySide role) {
            if (side.isPresent()) return side.get() == role;
            return role == BiEntitySide.TARGET || biEntityCondition.isPresent();
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("clear", false).forGetter(Config::clear),
            LoggedOptionalField.strict("message", DeathMessage.CODEC).forGetter(Config::message),
            LoggedOptionalField.strict("side", BiEntitySide.CODEC).forGetter(Config::side),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::biEntityCondition),
            LoggedOptionalField.strict("damage_condition", DamageCondition.CODEC).forGetter(Config::damageCondition)
        ).apply(i, Config::new));
    }
}
