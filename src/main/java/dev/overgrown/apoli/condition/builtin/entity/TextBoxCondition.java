package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.power.builtin.GuiPower;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public final class TextBoxCondition implements ConditionType<EntityCtx, TextBoxCondition.Cfg> {
    public record Cfg(ResourceLocation gui, String textBox, Optional<List<String>> text, Optional<Pattern> pattern,
                      Optional<Comparison> comparison, Expression compareTo) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.fieldOf("gui").forGetter(Cfg::gui),
            Codec.STRING.fieldOf("text_box").forGetter(Cfg::textBox),
            SingleOrList.of(Codec.STRING).optionalFieldOf("text").forGetter(Cfg::text),
            GuiElement.TextBox.PATTERN.optionalFieldOf("pattern").forGetter(Cfg::pattern),
            Comparison.CODEC.optionalFieldOf("comparison").forGetter(Cfg::comparison),
            Expression.DOUBLE_OR_EXPR.optionalFieldOf("compare_to", Expression.constant(0)).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        LivingEntity entity = ctx.living();
        if (entity == null) return false;
        String typed = GuiPower.textValue(entity, cfg.gui(), cfg.textBox()).orElse("");
        if (cfg.text().isEmpty() && cfg.pattern().isEmpty() && cfg.comparison().isEmpty()) return !typed.isEmpty();
        Optional<List<String>> text = StrFill.texts(cfg.text(), entity);
        if (text.isPresent() && !text.get().contains(typed)) return false;
        if (cfg.pattern().isPresent() && !cfg.pattern().get().matcher(typed).matches()) return false;
        return cfg.comparison().isEmpty()
            || cfg.comparison().get().compare(GuiPower.number(typed), cfg.compareTo().eval(entity));
    }
}
