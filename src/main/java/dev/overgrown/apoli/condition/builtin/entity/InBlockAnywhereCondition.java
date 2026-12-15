package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public final class InBlockAnywhereCondition implements ConditionType<EntityCtx, InBlockAnywhereCondition.Cfg> {
    public record Cfg(BlockCondition blockCondition, Comparison comparison, int compareTo) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BlockCondition.CODEC.fieldOf("block_condition").forGetter(Cfg::blockCondition),
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER_EQUAL).forGetter(Cfg::comparison),
            Codec.INT.optionalFieldOf("compare_to", 1).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    private static final double INSET = 0.001;

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        AABB box = ctx.entity().getBoundingBox();
        int minX = Mth.floor(box.minX + INSET), maxX = Mth.floor(box.maxX - INSET);
        int minY = Mth.floor(box.minY + INSET), maxY = Mth.floor(box.maxY - INSET);
        int minZ = Mth.floor(box.minZ + INSET), maxZ = Mth.floor(box.maxZ - INSET);
        int stopAt = cfg.comparison == Comparison.GREATER_EQUAL ? cfg.compareTo : cfg.compareTo + 1;
        var level = ctx.level();
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        scan:
        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++) {
            if (count >= stopAt) break scan;
            pos.set(x, y, z);
            if (cfg.blockCondition.test(new BlockCtx(pos.immutable(), level.getBlockState(pos), level))) count++;
        }
        return cfg.comparison.compare(count, cfg.compareTo);
    }
}
