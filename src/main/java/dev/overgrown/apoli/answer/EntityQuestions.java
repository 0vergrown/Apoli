package dev.overgrown.apoli.answer;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.builtin.entity.AttributeCondition;
import dev.overgrown.apoli.condition.builtin.entity.PowerActiveCondition;
import dev.overgrown.apoli.condition.builtin.entity.ResourceCondition;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class EntityQuestions implements Codec<EntityCondition> {
    private static final String FIELD = "apoli:question";

    private final Codec<EntityCondition> codec;

    private EntityQuestions(Codec<EntityCondition> codec) {
        this.codec = codec;
    }

    public static Codec<EntityCondition> asking(Codec<EntityCondition> codec) {
        return new EntityQuestions(codec);
    }

    @Override
    public <T> DataResult<Pair<EntityCondition, T>> decode(DynamicOps<T> ops, T input) {
        Questions questions = Questions.current();
        if (questions == null) return codec.decode(ops, input);
        int mark = questions.mark();
        return codec.decode(ops, input).map(pair -> {
            Number received = ops.getMap(input).result().map(map -> received(ops, map)).orElse(null);
            EntityCondition condition = pair.getFirst();
            if (received == null && questions.received()) return pair;
            EntityCondition asked = received == null
                ? ask(questions, condition, mark)
                : answered(questions, condition, mark, received.longValue());
            return asked == condition ? pair : Pair.of(asked, pair.getSecond());
        });
    }

    private static <T> Number received(DynamicOps<T> ops, MapLike<T> map) {
        T value = map.get(FIELD);
        return value == null ? null : ops.getNumberValue(value).result().orElse(null);
    }

    private static EntityCondition answered(Questions questions, EntityCondition condition, int mark, long received) {
        questions.take(mark);
        KnownBy knownBy = (received & 1L) != 0L ? KnownBy.SERVER : KnownBy.HOLDER;
        return condition.with(new Question(received >> 1, knownBy, List.of(), false, null));
    }

    private static EntityCondition ask(Questions questions, EntityCondition condition, int mark) {
        ResourceLocation type = condition.typeId();
        KnownBy knownBy = ConditionTypes.ENTITY.knownBy(type);
        List<ResourceLocation> resources = List.of();
        if (condition.config() instanceof ResourceCondition.Cfg cfg) {
            resources = List.of(cfg.resource());
        } else if (condition.config() instanceof AttributeCondition.Cfg cfg) {
            knownBy = AttributeQuestions.knownBy(cfg.attribute());
        } else if (condition.config() instanceof PowerActiveCondition.Cfg cfg) {
            cfg.power().ifPresent(questions::follow);
            questions.follow(cfg.tags());
        }
        if (ConditionTypes.ENTITY.combines(type)) return condition;
        boolean costly = ConditionTypes.ENTITY.costly(type);
        for (Question inner : questions.take(mark)) {
            knownBy = knownBy.or(inner.knownBy());
            resources = Questions.join(resources, inner.resources());
            costly |= inner.costly();
        }
        if (knownBy == KnownBy.EVERYONE && resources.isEmpty()) return condition;
        Question question = new Question(Question.nextId(), knownBy, resources, costly,
            ctx -> condition.testHere(ctx) ? 1.0 : 0.0);
        questions.add(question);
        return condition.with(question);
    }

    @Override
    public <T> DataResult<T> encode(EntityCondition condition, DynamicOps<T> ops, T prefix) {
        DataResult<T> encoded = codec.encode(condition, ops, prefix);
        Question question = condition.question();
        if (question == null || !question.needed()) return encoded;
        long sent = question.id() << 1 | (question.knownBy() == KnownBy.SERVER ? 1L : 0L);
        return encoded.flatMap(map -> ops.mergeToMap(map, ops.createString(FIELD), ops.createLong(sent)));
    }

    @Override
    public String toString() {
        return codec.toString();
    }
}
