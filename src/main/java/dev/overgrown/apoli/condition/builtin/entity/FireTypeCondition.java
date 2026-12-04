package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.compat.fire.FireTypes;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class FireTypeCondition implements ConditionType<EntityCtx, FireTypeCondition.Cfg> {
    public record Cfg(List<ResourceLocation> fireTypes, String[] keys) {
        static Cfg of(List<ResourceLocation> fireTypes) {
            String[] keys = new String[fireTypes.size()];
            for (int i = 0; i < keys.length; i++) keys[i] = FireTypes.key(fireTypes.get(i));
            return new Cfg(List.copyOf(fireTypes), keys);
        }
    }

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SingleOrList.of(IdCodecs.ID).fieldOf("fire_type").forGetter(Cfg::fireTypes)
    ).apply(i, Cfg::of));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        String current = FireTypes.current(ctx.raw());
        for (String key : cfg.keys()) {
            if (key.equals(current)) return true;
        }
        return false;
    }
}
