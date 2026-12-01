package dev.overgrown.apoli.compat.exposure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;

import java.util.Optional;

public final class PictureConfigs {
    private PictureConfigs() {}

    public record OnPicture(Optional<BiEntityAction> bientityAction, Optional<BiEntityCondition> bientityCondition,
                            Optional<EntityAction> entityAction, Optional<BlockAction> blockAction,
                            Optional<Boolean> selfie, Optional<Boolean> flash) {
        public static final MapCodec<OnPicture> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_action", BiEntityAction.CODEC).forGetter(OnPicture::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(OnPicture::bientityCondition),
            LoggedOptionalField.strict("entity_action", EntityAction.CODEC).forGetter(OnPicture::entityAction),
            LoggedOptionalField.strict("block_action", BlockAction.CODEC).forGetter(OnPicture::blockAction),
            LoggedOptionalField.strict("selfie", Codec.BOOL).forGetter(OnPicture::selfie),
            LoggedOptionalField.strict("flash", Codec.BOOL).forGetter(OnPicture::flash)
        ).apply(i, OnPicture::new));
    }

    public record WhenPictured(Optional<BiEntityAction> bientityAction, Optional<BiEntityCondition> bientityCondition,
                               Optional<EntityAction> entityAction) {
        public static final MapCodec<WhenPictured> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_action", BiEntityAction.CODEC).forGetter(WhenPictured::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(WhenPictured::bientityCondition),
            LoggedOptionalField.strict("entity_action", EntityAction.CODEC).forGetter(WhenPictured::entityAction)
        ).apply(i, WhenPictured::new));
    }

    public record Prevent(Optional<BiEntityCondition> bientityCondition, boolean hide, boolean subject,
                          boolean takenFrom) {
        public static final MapCodec<Prevent> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Prevent::bientityCondition),
            Codec.BOOL.optionalFieldOf("hide", true).forGetter(Prevent::hide),
            Codec.BOOL.optionalFieldOf("subject", true).forGetter(Prevent::subject),
            Codec.BOOL.optionalFieldOf("taken_from", true).forGetter(Prevent::takenFrom)
        ).apply(i, Prevent::new));
    }
}
