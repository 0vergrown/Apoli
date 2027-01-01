package dev.overgrown.apoli.client;

import dev.overgrown.apoli.answer.KnownBy;
import dev.overgrown.apoli.answer.Question;
import dev.overgrown.apoli.compat.replay.ReplayProgress;
import dev.overgrown.apoli.network.payload.HolderAnswersS2C;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public final class ClientAnswers {
    private static final Int2ObjectOpenHashMap<Long2DoubleOpenHashMap> BY_ENTITY = new Int2ObjectOpenHashMap<>();

    private ClientAnswers() {}

    public static void apply(HolderAnswersS2C payload) {
        ReplayProgress.changes(payload.entityId());
        long[] ids = payload.ids();
        if (payload.startsOver()) BY_ENTITY.remove(payload.entityId());
        if (ids.length == 0) return;
        Long2DoubleOpenHashMap answers = BY_ENTITY.get(payload.entityId());
        if (answers == null) {
            answers = new Long2DoubleOpenHashMap(ids.length);
            answers.defaultReturnValue(Double.NaN);
            BY_ENTITY.put(payload.entityId(), answers);
        }
        for (int i = 0; i < ids.length; i++) answers.put(ids[i], payload.values()[i]);
    }

    public static double find(Entity entity, Question question) {
        if (BY_ENTITY.isEmpty()) return Double.NaN;
        if (question.knownBy() != KnownBy.SERVER && entity == Minecraft.getInstance().player) return Double.NaN;
        Long2DoubleOpenHashMap answers = BY_ENTITY.get(entity.getId());
        return answers == null ? Double.NaN : answers.get(question.id());
    }

    public static void forEach(Consumer<HolderAnswersS2C> action) {
        for (Int2ObjectMap.Entry<Long2DoubleOpenHashMap> entry : BY_ENTITY.int2ObjectEntrySet()) {
            Long2DoubleOpenHashMap answers = entry.getValue();
            long[] ids = answers.keySet().toLongArray();
            double[] values = new double[ids.length];
            for (int i = 0; i < ids.length; i++) values[i] = answers.get(ids[i]);
            action.accept(new HolderAnswersS2C(entry.getIntKey(), true, ids, values));
        }
    }

    public static void forget(int entityId) {
        BY_ENTITY.remove(entityId);
    }

    public static void clear() {
        BY_ENTITY.clear();
    }
}
