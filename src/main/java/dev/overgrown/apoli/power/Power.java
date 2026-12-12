package dev.overgrown.apoli.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.skill.Skill;
import dev.overgrown.apoli.skill.SkillInfo;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public record Power(
    ResourceLocation typeId,
    Optional<Component> name,
    Optional<Component> description,
    Optional<EntityCondition> condition,
    boolean hidden,
    List<String> tags,
    Optional<SkillInfo> skill,
    Object config
) {
    public Power {
        typeId = PowerTypeRegistry.resolveId(typeId);
        tags = List.copyOf(tags);
    }

    public boolean hasTag(String tag) {
        for (int i = 0; i < tags.size(); i++) {
            if (tags.get(i).equals(tag)) return true;
        }
        return false;
    }

    public Optional<Skill> toSkill(ResourceLocation id) {
        return skill.map(info -> new Skill(
            id, info.parent(), displayName(id), displayDescription(id), info.icon(), info.frame(),
            List.of(id), info.condition(), info.visibilityCondition(),
            info.excludes(), info.cost(), info.order(), info.reward(), info.placement()));
    }

    public PowerType<?> type() {
        return PowerTypeRegistry.get(typeId);
    }

    public Component displayName(ResourceLocation id) {
        return StrFill.viewer(name.orElseGet(() -> Component.translatable(translationKey(id, "name"))));
    }

    public Component displayDescription(ResourceLocation id) {
        return StrFill.viewer(description.orElseGet(() -> Component.translatable(translationKey(id, "description"))));
    }

    public static String translationKey(ResourceLocation id, String suffix) {
        return TextComponent.autoKey(id, suffix);
    }

    public static final Codec<Power> CODEC = ResourceLocation.CODEC.partialDispatch(
        "type",
        (Power p) -> DataResult.success(p.typeId()),
        id -> {
            ResourceLocation canonical = PowerTypeRegistry.resolveId(id);
            PowerType<?> type = PowerTypeRegistry.get(canonical);
            if (type == null) return DataResult.<Codec<? extends Power>>error(() -> "Unknown power type: " + id);
            return DataResult.<Codec<? extends Power>>success(buildMapCodec(canonical, type).codec());
        }
    );

    private static <C> MapCodec<Power> buildMapCodec(ResourceLocation typeId, PowerType<C> type) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
            LoggedOptionalField.of("name", TextComponent.CODEC).forGetter(Power::name),
            LoggedOptionalField.of("description", TextComponent.CODEC).forGetter(Power::description),
            LoggedOptionalField.strict("condition", EntityCondition.CODEC).forGetter(Power::condition),
            Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Power::hidden),
            SingleOrList.of(Codec.STRING).optionalFieldOf("tags", List.of()).forGetter(Power::tags),
            LoggedOptionalField.of("skill", SkillInfo.CODEC).forGetter(Power::skill),
            type.configCodec().forGetter((Power p) -> {
                @SuppressWarnings("unchecked")
                C cfg = (C) p.config();
                return cfg;
            })
        ).apply(instance, (name, desc, cond, hidden, tags, skill, cfg) ->
            new Power(typeId, name, desc, cond, hidden, tags, skill, cfg)));
    }
}
