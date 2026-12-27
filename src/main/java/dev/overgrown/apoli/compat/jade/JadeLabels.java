package dev.overgrown.apoli.compat.jade;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.ClientLabelState;
import dev.overgrown.apoli.power.builtin.ModifyJadeLabelPower;
import dev.overgrown.apoli.power.builtin.ModifyLabelRenderPower.LabelMode;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.IElement;
import snownee.jade.overlay.RayTracing;

import java.util.List;

final class JadeLabels {
    private static final int AFTER_OTHER_PLUGINS = 10000;
    private static final ResourceLocation LINE = Apoli.id("jade_line");

    private JadeLabels() {}

    static void register(IWailaClientRegistration registration) {
        registration.addRayTraceCallback(AFTER_OTHER_PLUGINS, (hit, accessor, original) ->
            accessor instanceof EntityAccessor target && hides(target.getEntity()) ? null : accessor);
        registration.addTooltipCollectedCallback(AFTER_OTHER_PLUGINS, JadeLabels::relabel);
        try {
            RayTracing.ENTITY_FILTER = RayTracing.ENTITY_FILTER.and(entity -> !hides(entity));
        } catch (LinkageError e) {
            Apoli.LOGGER.warn("[Apoli] This Jade version can't look past a hidden entity, so nothing shows while one is in the way");
        }
    }

    @Nullable
    private static ClientLabelState.Choice<ModifyJadeLabelPower.Config> choose(Entity entity) {
        return ClientLabelState.choose(entity, Minecraft.getInstance().getCameraEntity(), ModifyJadeLabelPower.Config.class);
    }

    private static boolean hides(Entity entity) {
        ClientLabelState.Choice<ModifyJadeLabelPower.Config> choice = choose(entity);
        return choice != null && choice.config().renderMode() == LabelMode.HIDE_COMPLETELY;
    }

    private static void relabel(IBoxElement root, Accessor<?> accessor) {
        if (!(accessor instanceof EntityAccessor target)) return;
        ClientLabelState.Choice<ModifyJadeLabelPower.Config> choice = choose(target.getEntity());
        if (choice == null) return;

        ModifyJadeLabelPower.Config cfg = choice.config();
        ModifyJadeLabelPower.Content content = ModifyJadeLabelPower.Content.unpack(cfg, choice.text());
        ITooltip tooltip = root.getTooltip();

        if (!cfg.hiddenElements().isEmpty()) {
            for (ResourceLocation id : cfg.hiddenElements()) tooltip.remove(id);
            if (cfg.hiddenElements().contains(JadeIds.CORE_ROOT_ICON)) root.setIcon(null);
        } else if (cfg.renderMode() == LabelMode.HIDE_PARTIALLY) {
            List<IElement> name = tooltip.get(JadeIds.CORE_OBJECT_NAME);
            tooltip.clear();
            if (!name.isEmpty()) tooltip.add(name);
        }

        int next = 0;
        for (ResourceLocation id : cfg.elements().keySet()) {
            if (next == content.elements().size()) break;
            tooltip.replace(id, styled(id, content.elements().get(next++)));
        }
        if (!blank(content.text())) {
            tooltip.replace(JadeIds.CORE_OBJECT_NAME, styled(JadeIds.CORE_OBJECT_NAME, content.text()));
        }

        int line = below(tooltip);
        for (Component text : content.lines()) {
            if (!blank(text)) tooltip.add(line++, styled(LINE, text), LINE);
        }
    }

    private static int below(ITooltip tooltip) {
        for (int line = 0; line < tooltip.size(); line++) {
            for (IElement element : tooltip.get(line, IElement.Align.LEFT)) {
                if (JadeIds.CORE_OBJECT_NAME.equals(element.getTag())) return line + 1;
            }
        }
        return 0;
    }

    private static boolean blank(Component text) {
        return text.getString().isEmpty();
    }

    private static MutableComponent styled(ResourceLocation id, Component text) {
        IThemeHelper theme = IThemeHelper.get();
        MutableComponent base = JadeIds.CORE_OBJECT_NAME.equals(id) ? theme.title("")
            : JadeIds.CORE_MOD_NAME.equals(id) ? theme.modName("") : theme.info("");
        return base.append(text);
    }
}
