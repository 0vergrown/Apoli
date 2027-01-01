package dev.overgrown.apoli.effects;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.PowerContainerAttachment;
import dev.overgrown.apoli.compat.replay.ReplayServers;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.Util;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CustomMobEffect extends MobEffect {
    private static final String SOURCE_PREFIX = "effect/";
    private static final int AMBIENT_ALPHA = Mth.floor(38.25F);

    public final ResourceLocation id;
    public final ResourceLocation source;
    public volatile Optional<String> name;
    public volatile Optional<ResourceLocation> icon;
    private volatile MobEffectCategory category;
    private volatile int color;
    private volatile Grants grants;
    private volatile String descriptionId;

    CustomMobEffect(ResourceLocation id, MobEffectCategory category, int color, List<ResourceLocation> powers,
                    Map<Integer, List<ResourceLocation>> amplifierPowers, Optional<String> name, Optional<ResourceLocation> icon) {
        super(category, color);
        this.id = id;
        this.source = Apoli.id(SOURCE_PREFIX + id.getNamespace() + "/" + id.getPath());
        this.category = category;
        this.color = color;
        this.grants = Grants.of(powers, amplifierPowers);
        this.name = name;
        this.icon = icon;
        this.descriptionId = name.orElseGet(() -> Util.makeDescriptionId("effect", id));
    }

    public void copyFrom(CustomMobEffect source) {
        this.category = source.category;
        this.color = source.color;
        this.grants = source.grants;
        this.name = source.name;
        this.icon = source.icon;
        this.descriptionId = source.descriptionId;
    }

    public List<ResourceLocation> powers() {
        return grants.base;
    }

    public boolean hasAmplifierPowers() {
        return grants.amplifiers.length > 0;
    }

    @Override
    public @NotNull MobEffectCategory getCategory() {
        return category;
    }

    @Override
    public int getColor() {
        return color;
    }

    @Override
    public boolean isBeneficial() {
        return category == MobEffectCategory.BENEFICIAL;
    }

    @Override
    public @NotNull ParticleOptions createParticleOptions(@NotNull MobEffectInstance instance) {
        int alpha = instance.isAmbient() ? AMBIENT_ALPHA : 255;
        return ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, FastColor.ARGB32.color(alpha, color));
    }

    @Override
    public void onEffectStarted(@NotNull LivingEntity livingEntity, int amplifier) {
        if (hasAmplifierPowers()) {
            MobEffectInstance live = livingEntity.getEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(this));
            if (live != null) amplifier = live.getAmplifier();
        }
        syncPowers(livingEntity, amplifier);
    }

    public void syncPowers(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide() || ReplayServers.running()) return;
        Grants current = grants;
        List<ResourceLocation> wanted = current.at(amplifier);
        PowerContainer holder = null;
        for (int i = 0; i < wanted.size(); i++) {
            ResourceLocation power = wanted.get(i);
            if (ApoliPowers.get(power) == null) continue;
            if (holder == null) {
                holder = PowerContainerAttachment.getOrCreate(entity);
                if (holder == null) return;
            }
            holder.addPower(power, source);
        }
        if (current.amplifiers.length == 0) return;
        if (holder == null && (holder = PowerContainer.of(entity)) == null) return;
        for (int i = 0; i < current.all.size(); i++) {
            ResourceLocation power = current.all.get(i);
            if (!wanted.contains(power)) holder.removePower(power, source);
        }
    }

    static boolean isSource(ResourceLocation id) {
        return id.getPath().startsWith(SOURCE_PREFIX) && id.getNamespace().equals(Apoli.MOD_ID);
    }

    public void revokePowers(PowerContainer holder) {
        holder.removeAllFromSource(source);
        List<ResourceLocation> granted = grants.all;
        for (int i = 0; i < granted.size(); i++) holder.removePower(granted.get(i), id);
    }

    private record Grants(List<ResourceLocation> base, int[] amplifiers, List<List<ResourceLocation>> tiers,
                          List<ResourceLocation> all) {
        private static final int[] NONE = new int[0];

        static Grants of(List<ResourceLocation> powers, Map<Integer, List<ResourceLocation>> byAmplifier) {
            List<ResourceLocation> base = List.copyOf(powers);
            if (byAmplifier.isEmpty()) return new Grants(base, NONE, List.of(), base);
            int[] amplifiers = byAmplifier.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
            List<List<ResourceLocation>> tiers = new ArrayList<>(amplifiers.length);
            Set<ResourceLocation> all = new LinkedHashSet<>(base);
            for (int amplifier : amplifiers) {
                List<ResourceLocation> tier = List.copyOf(byAmplifier.get(amplifier));
                tiers.add(tier);
                all.addAll(tier);
            }
            return new Grants(base, amplifiers, List.copyOf(tiers), List.copyOf(all));
        }

        List<ResourceLocation> at(int amplifier) {
            List<ResourceLocation> found = base;
            for (int i = 0; i < amplifiers.length && amplifiers[i] <= amplifier; i++) found = tiers.get(i);
            return found;
        }
    }

    @Override
    public @NotNull String getDescriptionId() {
        return descriptionId;
    }
}
