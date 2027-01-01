package dev.overgrown.apoli.answer;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.network.payload.HolderAnswersS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class HolderAnswers {
    private static final Question[] NO_QUESTIONS = new Question[0];
    private static final int COSTLY_INTERVAL = 5;

    private static int generation = -1;
    private static Map<ResourceLocation, Question[]> byPower = Map.of();
    private static int[] changed = new int[8];

    private HolderAnswers() {}

    public static final class State {
        private static final State EMPTY = new State(NO_QUESTIONS, false);

        private final Question[] questions;
        private final double[] answers;
        private boolean startsOver;

        private State(Question[] questions, boolean startsOver) {
            this.questions = questions;
            this.answers = new double[questions.length];
            this.startsOver = startsOver;
            Arrays.fill(answers, Double.NaN);
        }
    }

    public static State stateFor(Collection<ResourceLocation> powers, @Nullable State previous) {
        Map<ResourceLocation, Question[]> known = questionsByPower();
        Map<Long, Question> questions = null;
        if (!known.isEmpty()) {
            for (ResourceLocation power : powers) {
                Question[] own = known.get(power);
                if (own == null) continue;
                if (questions == null) questions = new LinkedHashMap<>();
                for (Question question : own) questions.putIfAbsent(question.id(), question);
            }
        }
        if (questions != null) return new State(questions.values().toArray(NO_QUESTIONS), true);
        boolean answered = previous != null && (previous.questions.length > 0 || previous.startsOver);
        return answered ? new State(NO_QUESTIONS, true) : State.EMPTY;
    }

    private static Map<ResourceLocation, Question[]> questionsByPower() {
        int now = ApoliPowers.generation();
        if (now != generation) {
            generation = now;
            byPower = collect();
        }
        return byPower;
    }

    private static Map<ResourceLocation, Question[]> collect() {
        Map<ResourceLocation, Question[]> found = new HashMap<>();
        for (Map.Entry<ResourceLocation, Power> entry : ApoliPowers.view().entrySet()) {
            PowerType<?> type = entry.getValue().type();
            if (type == null || !type.shownToOthers()) continue;
            Map<Long, Question> questions = new LinkedHashMap<>();
            follow(entry.getKey(), questions, new HashSet<>());
            if (!questions.isEmpty()) found.put(entry.getKey(), questions.values().toArray(NO_QUESTIONS));
        }
        return found;
    }

    private static void follow(ResourceLocation powerId, Map<Long, Question> into, Set<ResourceLocation> seen) {
        Power power = ApoliPowers.get(powerId);
        if (power == null || !seen.add(powerId)) return;
        Asked asked = power.asked();
        for (Question question : asked.questions()) {
            if (question.needed()) into.putIfAbsent(question.id(), question);
        }
        for (ResourceLocation other : asked.powers()) follow(other, into, seen);
        for (String tag : asked.tags()) {
            for (ResourceLocation other : ApoliPowers.withTag(tag)) follow(other, into, seen);
        }
    }

    public static void tick(Entity entity, PowerContainerImpl container) {
        State state = container.answers();
        Question[] questions = state.questions;
        if (questions.length == 0 && !state.startsOver) return;
        EntityCtx ctx = EntityCtx.of(entity, entity.level());
        boolean askCostly = (entity.tickCount + entity.getId()) % COSTLY_INTERVAL == 0;
        int count = 0;
        for (int i = 0; i < questions.length; i++) {
            double before = state.answers[i];
            if (questions[i].costly() && !askCostly && !Double.isNaN(before)) continue;
            double now = questions[i].ask(ctx);
            if (now == before || Double.isNaN(now)) continue;
            state.answers[i] = now;
            if (count == changed.length) changed = Arrays.copyOf(changed, count * 2);
            changed[count++] = i;
        }
        if (count == 0 && !state.startsOver) return;
        long[] ids = new long[count];
        double[] values = new double[count];
        for (int i = 0; i < count; i++) {
            ids[i] = questions[changed[i]].id();
            values[i] = state.answers[changed[i]];
        }
        ApoliNetwork.broadcastHolderAnswers(entity, new HolderAnswersS2C(entity.getId(), state.startsOver, ids, values));
        state.startsOver = false;
    }

    public static void syncTo(ServerPlayer viewer, Entity entity) {
        if (!(PowerContainer.of(entity) instanceof PowerContainerImpl container) || container.isEmpty()) return;
        State state = container.answers();
        Question[] questions = state.questions;
        if (questions.length == 0) return;
        EntityCtx ctx = EntityCtx.of(entity, entity.level());
        long[] ids = new long[questions.length];
        double[] values = new double[questions.length];
        for (int i = 0; i < questions.length; i++) {
            ids[i] = questions[i].id();
            double before = state.answers[i];
            values[i] = questions[i].costly() && !Double.isNaN(before) ? before : questions[i].ask(ctx);
        }
        ApoliNetwork.sendHolderAnswers(viewer, new HolderAnswersS2C(entity.getId(), true, ids, values));
    }
}
