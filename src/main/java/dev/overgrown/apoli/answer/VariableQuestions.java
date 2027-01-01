package dev.overgrown.apoli.answer;

import dev.overgrown.apoli.data.expr.ExprVar;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.gui.GuiTokens;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

public final class VariableQuestions {
    private static final Set<String> HOLDER = Set.of("food", "saturation", "xp_level", "xp_progress", "attack_charge",
        "fall_distance", "night_vision");
    private static final Set<String> RESOURCES = Set.of("resource", "has_resource", "resource_contains", "resource_index_of");

    private VariableQuestions() {}

    private record Shared(ExprVar here, Question question) implements ExprVar {
        @Override
        public double get(@Nullable Entity entity, @Nullable PowerContainer container, @Nullable Level level, double value) {
            if (entity != null && entity.level().isClientSide()) {
                double known = Question.find(entity, question);
                if (!Double.isNaN(known)) return known;
            }
            return here.get(entity, container, level, value);
        }
    }

    public static ExprVar variable(String name, ExprVars.ResolvedVar resolved) {
        if (resolved.needsPeer()) return resolved.accessor();
        if (HOLDER.contains(name) || GuiTokens.named(name, GuiTokens.SLIDER_PREFIX)
            || GuiTokens.named(name, GuiTokens.TEXT_PREFIX)) {
            return shared(name, resolved, KnownBy.HOLDER, List.of(), false);
        }
        if (name.indexOf(':') < 0) return resolved.accessor();
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id == null ? resolved.accessor() : shared(name, resolved, KnownBy.EVERYONE, List.of(id), false);
    }

    public static ExprVar ofPower(String function, ResourceLocation id, String source, ExprVars.ResolvedVar resolved) {
        if (resolved.needsPeer() || !RESOURCES.contains(function)) return resolved.accessor();
        return shared(source, resolved, KnownBy.EVERYONE, List.of(id), false);
    }

    public static ExprVar bracketed(String function, List<String> args, String source, ExprVars.ResolvedVar resolved) {
        if (resolved.needsPeer() || args.isEmpty()) return resolved.accessor();
        if (function.equals("nbt") || function.equals("data")) {
            String from = args.get(0);
            if (args.size() > 1 && from.equals("storage")) return shared(source, resolved, KnownBy.SERVER, List.of(), true);
            if (args.size() > 1 && from.equals("block")) return resolved.accessor();
            return shared(source, resolved, KnownBy.HOLDER, List.of(), true);
        }
        if (!function.equals("attribute")) return resolved.accessor();
        ResourceLocation id = ResourceLocation.tryParse(args.get(0));
        KnownBy knownBy = id == null ? KnownBy.EVERYONE : AttributeQuestions.knownBy(id);
        return knownBy == KnownBy.EVERYONE ? resolved.accessor() : shared(source, resolved, knownBy, List.of(), false);
    }

    private static ExprVar shared(String source, ExprVars.ResolvedVar resolved, KnownBy knownBy,
                                  List<ResourceLocation> resources, boolean costly) {
        ExprVar here = resolved.accessor();
        Question question = new Question(idOf(source), knownBy, resources, costly, ctx ->
            here.get(ctx.entity(), resolved.needsContainer() ? PowerContainer.of(ctx.entity()) : null, null, 0.0));
        Questions questions = Questions.current();
        if (questions != null) questions.add(question);
        return new Shared(here, question);
    }

    private static long idOf(String source) {
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == ' ') continue;
            hash = (hash ^ c) * 0x100000001b3L;
        }
        hash ^= hash >>> 32;
        return hash | Long.MIN_VALUE;
    }
}
