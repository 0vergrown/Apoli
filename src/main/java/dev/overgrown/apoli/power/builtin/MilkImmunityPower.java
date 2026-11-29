package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.effects.CustomEffect;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import dev.overgrown.apoli.power.PowerTypeGate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class MilkImmunityPower extends PowerType<MilkImmunityPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("milk_immunity");
    private static final PowerTypeGate IN_USE = new PowerTypeGate(CANONICAL);

    public record Config(Optional<ResourceLocation> effect, List<ResourceLocation> effects,
                         Optional<List<MobEffectCategory>> effectType, boolean inverted) {
        private boolean protects(Holder<MobEffect> target) {
            if (effect.isEmpty() && effects.isEmpty() && effectType.isEmpty()) return !inverted;
            ResourceLocation id = target.unwrapKey().map(ResourceKey::location).orElse(null);
            boolean listed = effect.isPresent() && effect.get().equals(id) || effects.contains(id)
                || effectType.isPresent() && effectType.get().contains(target.value().getCategory());
            return inverted != listed;
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.optionalFieldOf("effect").forGetter(Config::effect),
            SingleOrList.of(IdCodecs.ID).optionalFieldOf("effects", List.of()).forGetter(Config::effects),
            LoggedOptionalField.strict("effect_type", SingleOrList.of(CustomEffect.CATEGORY_CODEC)).forGetter(Config::effectType),
            Codec.BOOL.optionalFieldOf("inverted", false).forGetter(Config::inverted)
        ).apply(i, Config::new));
    }

    public static Map<Holder<MobEffect>, MobEffectInstance> protectedEffects(LivingEntity entity, Map<Holder<MobEffect>, MobEffectInstance> active) {
        if (active.isEmpty() || !IN_USE.inUse()) return Map.of();
        Map<Holder<MobEffect>, MobEffectInstance> kept = new HashMap<>();
        active.forEach((effect, instance) -> {
            if (PowerLookup.anyActive(entity, CANONICAL, Config.class, Config::protects, effect)) kept.put(effect, instance);
        });
        return kept;
    }
}
