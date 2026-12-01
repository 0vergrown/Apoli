package dev.overgrown.apoli.compat.exposure.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.compat.exposure.action.TakePictureAction;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.Expression;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class PictureCondition implements ConditionType<ItemCtx, PictureCondition.Cfg> {
    public record Cfg(Optional<TakePictureAction.Film> film, Optional<Boolean> selfie, Optional<Boolean> takenByHolder,
                      Optional<List<ResourceLocation>> dimension, Optional<List<ResourceLocation>> biome,
                      Optional<List<ResourceLocation>> structure, Optional<List<ResourceLocation>> entityType,
                      Optional<Boolean> hasCenter, Optional<Comparison> comparison, Expression compareTo) {}

    private static final Codec<List<ResourceLocation>> IDS = SingleOrList.of(IdCodecs.ID);

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("film", TakePictureAction.Film.CODEC).forGetter(Cfg::film),
            LoggedOptionalField.strict("selfie", Codec.BOOL).forGetter(Cfg::selfie),
            LoggedOptionalField.strict("taken_by_holder", Codec.BOOL).forGetter(Cfg::takenByHolder),
            LoggedOptionalField.strict("dimension", IDS).forGetter(Cfg::dimension),
            LoggedOptionalField.strict("biome", IDS).forGetter(Cfg::biome),
            LoggedOptionalField.strict("structure", IDS).forGetter(Cfg::structure),
            LoggedOptionalField.strict("entity_type", IDS).forGetter(Cfg::entityType),
            LoggedOptionalField.strict("has_center", Codec.BOOL).forGetter(Cfg::hasCenter),
            Comparison.CODEC.optionalFieldOf("comparison").forGetter(Cfg::comparison),
            Expression.INT_OR_EXPR.optionalFieldOf("compare_to", Expression.constant(1)).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, ItemCtx ctx) {
        Frame frame = Pictures.frame(ctx.stack());
        if (frame == null) return false;
        if (cfg.film().isPresent() && cfg.film().get().type() != frame.type()) return false;
        if (cfg.selfie().isPresent() && cfg.selfie().get() != Pictures.selfie(frame)) return false;
        if (cfg.takenByHolder().isPresent()
            && cfg.takenByHolder().get() != (ctx.holder() != null && frame.photographer().matches(ctx.holder()))) return false;
        CompoundTag data = frame.extraData();
        if (cfg.dimension().isPresent() && !contains(cfg.dimension().get(), data.getString("dimension"))) return false;
        if (cfg.biome().isPresent() && !contains(cfg.biome().get(), data.getString("biome"))) return false;
        if (cfg.structure().isPresent() && data.getList("structures", Tag.TAG_STRING).stream()
            .noneMatch(tag -> contains(cfg.structure().get(), tag.getAsString()))) return false;
        if (cfg.entityType().isPresent() && frame.entitiesInFrame().stream()
            .noneMatch(subject -> cfg.entityType().get().contains(subject.id()))) return false;
        if (cfg.hasCenter().isPresent() && cfg.hasCenter().get() != Pictures.center(frame).isPresent()) return false;
        return cfg.comparison().isEmpty()
            || cfg.comparison().get().compare(frame.entitiesInFrame().size(), cfg.compareTo().eval(ctx.holder()));
    }

    private static boolean contains(List<ResourceLocation> ids, String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        return id != null && ids.contains(id);
    }
}
