package dev.overgrown.apoli.client;

import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.builtin.LabelPower;
import dev.overgrown.apoli.power.builtin.ModifyLabelRenderPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public final class ClientLabelState {
    private ClientLabelState() {}

    private static final Map<Integer, Map<ResourceLocation, Component>> LABELS = new ConcurrentHashMap<>();

    public record Pick(@Nullable Component text, ModifyLabelRenderPower.LabelMode mode) {}

    public record Choice<C extends LabelPower.Settings>(C config, Component text) {}

    public static void apply(int entityId, Map<ResourceLocation, Component> texts) {
        if (texts.isEmpty()) {
            LABELS.remove(entityId);
        } else {
            LABELS.put(entityId, texts);
        }
    }

    public static void removeEntity(int entityId) {
        LABELS.remove(entityId);
    }

    public static void clear() {
        LABELS.clear();
    }

    @Nullable
    public static Pick pick(Entity entity, @Nullable Entity viewer) {
        Choice<ModifyLabelRenderPower.Config> choice = choose(entity, viewer, ModifyLabelRenderPower.Config.class);
        if (choice == null) return null;
        Component text = choice.text();
        return new Pick(text.getString().isEmpty() && text.getSiblings().isEmpty() ? null : text, choice.config().renderMode());
    }

    @Nullable
    public static <C extends LabelPower.Settings> Choice<C> choose(Entity entity, @Nullable Entity viewer, Class<C> type) {
        Map<ResourceLocation, Component> texts = LABELS.get(entity.getId());
        if (texts == null) return null;

        C best = null;
        Component bestText = null;
        for (Map.Entry<ResourceLocation, Component> entry : texts.entrySet()) {
            Power power = ApoliPowers.get(entry.getKey());
            if (power == null || !type.isInstance(power.config())) continue;
            C cfg = type.cast(power.config());
            if (best != null && cfg.priority() <= best.priority()) continue;
            if (!viewerConditionsPass(cfg, entity, viewer)) continue;
            best = cfg;
            bestText = entry.getValue();
        }
        return best == null ? null : new Choice<>(best, bestText);
    }

    private static boolean viewerConditionsPass(LabelPower.Settings cfg, Entity entity, @Nullable Entity viewer) {
        if (cfg.entityCondition().isEmpty() && cfg.bientityCondition().isEmpty()) return true;
        if (viewer == null) return false;
        if (cfg.entityCondition().isPresent()
            && !cfg.entityCondition().get().test(EntityCtx.of(viewer, viewer.level()))) {
            return false;
        }
        if (cfg.bientityCondition().isPresent()) {
            return cfg.bientityCondition().get().test(new BiEntityCtx(viewer, entity, entity.level()));
        }
        return true;
    }
}
