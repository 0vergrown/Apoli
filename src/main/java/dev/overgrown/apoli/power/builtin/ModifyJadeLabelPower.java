package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.power.builtin.ModifyLabelRenderPower.LabelMode;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class ModifyJadeLabelPower extends LabelPower<ModifyJadeLabelPower.Config> {
    private static final Codec<Map<ResourceLocation, Component>> ELEMENTS =
        Codec.unboundedMap(IdCodecs.ID, TextComponent.CODEC).xmap(TreeMap::new, map -> map);

    public record Config(
        Optional<Component> text,
        Map<ResourceLocation, Component> elements,
        List<Component> lines,
        LabelMode renderMode,
        List<ResourceLocation> hiddenElements,
        int tickRate,
        int priority,
        Optional<EntityCondition> entityCondition,
        Optional<BiEntityCondition> bientityCondition,
        Optional<EntityAction> beforeParseAction,
        Optional<EntityAction> afterParseAction
    ) implements LabelPower.Settings {}

    public record Content(Component text, List<Component> elements, List<Component> lines) {
        Component pack() {
            MutableComponent packed = Component.empty().append(text);
            for (Component element : elements) packed.append(element);
            for (Component line : lines) packed.append(line);
            return packed;
        }

        public static Content unpack(Config cfg, Component packed) {
            List<Component> parts = packed.getSiblings();
            int elements = cfg.elements.size();
            if (parts.size() != 1 + elements + cfg.lines.size()) {
                return new Content(Component.empty(), List.of(), List.of());
            }
            return new Content(parts.get(0), parts.subList(1, 1 + elements), parts.subList(1 + elements, parts.size()));
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("text", TextComponent.CODEC).forGetter(Config::text),
            LoggedOptionalField.of("elements", ELEMENTS, Map.of()).forGetter(Config::elements),
            LoggedOptionalField.of("lines", SingleOrList.listFirst(TextComponent.CODEC), List.of()).forGetter(Config::lines),
            LoggedOptionalField.of("render_mode", LabelMode.CODEC, LabelMode.DEFAULT).forGetter(Config::renderMode),
            LoggedOptionalField.of("hidden_elements", SingleOrList.of(IdCodecs.ID), List.of()).forGetter(Config::hiddenElements),
            LoggedOptionalField.of("tick_rate", Codec.INT, 20).forGetter(Config::tickRate),
            LoggedOptionalField.of("priority", Codec.INT, 0).forGetter(Config::priority),
            LoggedOptionalField.strict("entity_condition", EntityCondition.CODEC).forGetter(Config::entityCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            LoggedOptionalField.of("before_parse_action", EntityAction.CODEC).forGetter(Config::beforeParseAction),
            LoggedOptionalField.of("after_parse_action", EntityAction.CODEC).forGetter(Config::afterParseAction)
        ).apply(i, Config::new));
    }

    @Override
    protected Component content(Config cfg, LivingEntity owner) {
        return new Content(
            cfg.text.isEmpty() ? Component.empty() : resolve(cfg.text.get(), owner),
            resolve(cfg.elements.values(), owner),
            resolve(cfg.lines, owner)).pack();
    }

    private static List<Component> resolve(Iterable<Component> raw, LivingEntity owner) {
        List<Component> out = new ArrayList<>();
        for (Component text : raw) out.add(resolve(text, owner));
        return out;
    }
}
