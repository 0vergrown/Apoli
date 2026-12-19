package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.builtin.entity.ModifyEntityDataAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Nbt;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Optional;

public final class ModifyEntityRenderPower extends PowerType<ModifyEntityRenderPower.Config> {
    public record Config(
        Optional<EntityCondition> entityCondition,
        Optional<BiEntityCondition> bientityCondition,
        Optional<ResourceLocation> entityType,
        Optional<Nbt> nbt,
        List<ModifyEntityDataAction.Cfg> entityData,
        List<ResourceLocation> powers
    ) {
        public boolean matches(Entity holder, Entity seen) {
            if (entityCondition.isPresent() && !entityCondition.get().test(new EntityCtx(seen, seen.level()))) {
                return false;
            }
            return bientityCondition.isEmpty() || bientityCondition.get().test(new BiEntityCtx(holder, seen, seen.level()));
        }
    }

    private static final MapCodec<Config> CONFIG_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LoggedOptionalField.strict("entity_condition", EntityCondition.CODEC).forGetter(Config::entityCondition),
        LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
        IdCodecs.ID.optionalFieldOf("entity_type").forGetter(Config::entityType),
        Nbt.CODEC.optionalFieldOf("nbt").forGetter(Config::nbt),
        SingleOrList.of(ModifyEntityDataAction.CODEC.codec()).optionalFieldOf("entity_data", List.of()).forGetter(Config::entityData),
        SingleOrList.of(IdCodecs.ID).optionalFieldOf("powers", List.of()).forGetter(Config::powers)
    ).apply(i, Config::new));

    private static volatile int cachedGeneration = -1;
    private static volatile boolean cachedInUse;

    public static boolean inUse() {
        int generation = ApoliPowers.generation();
        if (generation != cachedGeneration) {
            cachedInUse = ApoliPowers.anyOfType(ApoliIds.MODIFY_ENTITY_RENDER);
            cachedGeneration = generation;
        }
        return cachedInUse;
    }

    @Override
    public MapCodec<Config> configCodec() {
        return CONFIG_CODEC;
    }
}
