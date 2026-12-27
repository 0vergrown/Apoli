package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

public final class WearingBackpackCondition implements ConditionType<EntityCtx, WearingBackpackCondition.Cfg> {
    public record Cfg(Optional<ItemCondition> itemCondition) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Cfg::itemCondition)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        LivingEntity living = ctx.living();
        return living != null && Backpacks.wears(living, backpack -> cfg.itemCondition().isEmpty()
            || cfg.itemCondition().get().test(new ItemCtx(backpack, ctx.level(), living)));
    }
}
