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
            boolean listed = effect.isPresent() && target.is(effect.get())
                || effectType.isPresent() && effectType.get().contains(target.value().getCategory());
            for (int i = 0; !listed && i < effects.size(); i++) listed = target.is(effects.get(i));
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
        if (active.isEmpty() || !IN_USE.inUse() || !PowerLookup.holdsType(entity, CANONICAL)) return Map.of();
        List<Config> configs = PowerLookup.active(entity, CANONICAL, Config.class);
        if (configs.isEmpty()) return Map.of();
        Map<Holder<MobEffect>, MobEffectInstance> kept = null;
        for (Map.Entry<Holder<MobEffect>, MobEffectInstance> entry : active.entrySet()) {
            for (int i = 0; i < configs.size(); i++) {
                if (!configs.get(i).protects(entry.getKey())) continue;
                if (kept == null) kept = new HashMap<>();
                kept.put(entry.getKey(), entry.getValue());
                break;
            }
        }
        return kept == null ? Map.of() : kept;
    }
}
