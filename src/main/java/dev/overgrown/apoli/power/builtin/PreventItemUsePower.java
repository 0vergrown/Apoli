package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.data.Hand;
import dev.overgrown.apoli.power.PowerType;

import java.util.List;
import java.util.Optional;

public final class PreventItemUsePower extends PowerType<PreventItemUsePower.Config> {
    public record Config(Optional<ItemCondition> itemCondition, List<Hand> hands) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            LoggedOptionalField.strict("hands", Hand.LIST_CODEC)
                .xmap(hands -> hands.orElse(Hand.BOTH), Optional::of).forGetter(Config::hands)
        ).apply(i, Config::new));
    }
}
