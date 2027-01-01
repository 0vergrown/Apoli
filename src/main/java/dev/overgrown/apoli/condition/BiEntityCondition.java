package dev.overgrown.apoli.condition;

import com.mojang.serialization.Codec;
import dev.overgrown.apoli.answer.Questions;
import dev.overgrown.apoli.codec.DispatchedTypeCodec;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.data.expr.ExprPeer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public record BiEntityCondition(ResourceLocation typeId, Object config, boolean inverted,
                                @Nullable ConditionType<BiEntityCtx, ?> type) {
    public BiEntityCondition(ResourceLocation typeId, Object config) {
        this(typeId, config, false);
    }

    public BiEntityCondition(ResourceLocation typeId, Object config, boolean inverted) {
        this(typeId, config, inverted, null);
    }

    public BiEntityCondition {
        typeId = ConditionTypes.BI_ENTITY.resolveId(typeId);
        type = ConditionTypes.BI_ENTITY.get(typeId);
    }

    public boolean test(BiEntityCtx ctx) {
        ConditionType<BiEntityCtx, ?> known = type != null ? type : ConditionTypes.BI_ENTITY.get(typeId);
        if (known == null) return true;
        Entity actor = ctx.actor();
        Entity target = ctx.target();
        if (actor == null && target == null) return inverted;
        @SuppressWarnings({"unchecked", "rawtypes"})
        ConditionType<BiEntityCtx, Object> raw = (ConditionType) known;
        Entity[] frame = ExprPeer.frame();
        Entity previousActor = frame[ExprPeer.ACTOR];
        Entity previousTarget = frame[ExprPeer.TARGET];
        frame[ExprPeer.ACTOR] = actor;
        frame[ExprPeer.TARGET] = target;
        try {
            return inverted != raw.test(config, ctx);
        } finally {
            frame[ExprPeer.ACTOR] = previousActor;
            frame[ExprPeer.TARGET] = previousTarget;
        }
    }

    public static final Codec<BiEntityCondition> CODEC = Questions.marking(DispatchedTypeCodec.createInvertible(
        "bi_entity_condition",
        id -> {
            ResourceLocation canonical = ConditionTypes.BI_ENTITY.resolveId(id);
            ConditionType<BiEntityCtx, ?> t = ConditionTypes.BI_ENTITY.get(canonical);
            return t == null ? null : new DispatchedTypeCodec.CodecLookup.Resolution(canonical, ConditionTypes.BI_ENTITY.applyAliasDefaults(id, t.codec()));
        },
        BiEntityCondition::new,
        BiEntityCondition::typeId,
        BiEntityCondition::config,
        BiEntityCondition::inverted
    ), condition -> ConditionTypes.BI_ENTITY.knownBy(condition.typeId()));
}
