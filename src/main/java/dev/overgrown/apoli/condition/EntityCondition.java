package dev.overgrown.apoli.condition;

import com.mojang.serialization.Codec;
import dev.overgrown.apoli.answer.EntityQuestions;
import dev.overgrown.apoli.answer.Question;
import dev.overgrown.apoli.codec.DispatchedTypeCodec;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public record EntityCondition(ResourceLocation typeId, Object config, boolean inverted, @Nullable Question question) {
    public EntityCondition(ResourceLocation typeId, Object config) {
        this(typeId, config, false);
    }

    public EntityCondition(ResourceLocation typeId, Object config, boolean inverted) {
        this(typeId, config, inverted, null);
    }

    public EntityCondition {
        typeId = ConditionTypes.ENTITY.resolveId(typeId);
    }

    public EntityCondition with(Question asked) {
        return new EntityCondition(typeId, config, inverted, asked);
    }

    public boolean test(EntityCtx ctx) {
        if (question != null && ctx.entity() != null && ctx.level().isClientSide()) {
            double known = Question.find(ctx.entity(), question);
            if (!Double.isNaN(known)) return inverted != (known != 0.0);
        }
        ConditionType<EntityCtx, ?> type = ConditionTypes.ENTITY.get(typeId);
        if (type == null) return true;
        if (ctx.entity() == null) return inverted;
        return inverted != run(type, ctx);
    }

    public boolean testHere(EntityCtx ctx) {
        ConditionType<EntityCtx, ?> type = ConditionTypes.ENTITY.get(typeId);
        return type != null && ctx.entity() != null && run(type, ctx);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private boolean run(ConditionType type, EntityCtx ctx) {
        return type.test(config, ctx);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof EntityCondition condition && inverted == condition.inverted
            && typeId.equals(condition.typeId) && Objects.equals(config, condition.config);
    }

    @Override
    public int hashCode() {
        return Objects.hash(typeId, config, inverted);
    }

    public static final Codec<EntityCondition> CODEC = EntityQuestions.asking(DispatchedTypeCodec.createInvertible(
        "entity_condition",
        id -> {
            ResourceLocation canonical = ConditionTypes.ENTITY.resolveId(id);
            ConditionType<EntityCtx, ?> t = ConditionTypes.ENTITY.get(canonical);
            return t == null ? null : new DispatchedTypeCodec.CodecLookup.Resolution(canonical, ConditionTypes.ENTITY.applyAliasDefaults(id, t.codec()));
        },
        EntityCondition::new,
        EntityCondition::typeId,
        EntityCondition::config,
        EntityCondition::inverted
    ));
}
