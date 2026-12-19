package dev.overgrown.apoli.enchantment.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicateType;
import net.minecraft.world.phys.shapes.Shapes;

public record UnobstructedPredicate(Vec3i offset) implements BlockPredicate {
    public static final Codec<UnobstructedPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        Vec3i.CODEC.optionalFieldOf("offset", Vec3i.ZERO).forGetter(UnobstructedPredicate::offset)
    ).apply(i, UnobstructedPredicate::new));

    private static final ResourceLocation ID = new ResourceLocation("unobstructed");
    private static BlockPredicateType<UnobstructedPredicate> type;

    public static void register() {
        if (BuiltInRegistries.BLOCK_PREDICATE_TYPE.containsKey(ID)) return;
        type = Registry.register(BuiltInRegistries.BLOCK_PREDICATE_TYPE, ID, () -> CODEC);
    }

    @Override
    public BlockPredicateType<?> type() {
        return type;
    }

    @Override
    public boolean test(WorldGenLevel level, BlockPos pos) {
        return level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()));
    }
}
