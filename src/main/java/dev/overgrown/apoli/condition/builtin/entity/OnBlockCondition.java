package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.entity.StagedLanding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class OnBlockCondition implements ConditionType<EntityCtx, OnBlockCondition.Cfg> {
    public record Cfg(Optional<BlockCondition> blockCondition) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Cfg::blockCondition)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        BlockPos on = standingOn(ctx.raw());
        if (on == null) return false;
        if (cfg.blockCondition.isEmpty()) return true;
        return cfg.blockCondition.get().test(new BlockCtx(on, ctx.level().getBlockState(on), ctx.level(), ctx.raw()));
    }

    public static @Nullable BlockPos standingOn(Entity entity) {
        boolean grounded = StagedLanding.isStaged(entity) ? StagedLanding.onGround(entity) : entity.onGround();
        return grounded ? entity.getOnPos() : null;
    }
}
